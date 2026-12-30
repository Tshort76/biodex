package dev.tlong.biodex.data.photo

import dev.tlong.biodex.domain.CoverChoice
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Coordinates
import dev.tlong.biodex.domain.PhotoReference
import dev.tlong.biodex.domain.PlaceAnswer
import dev.tlong.biodex.domain.SightingMetadata
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Write the thumbnail before the transaction so a saved photo always has a preview. */
class CaptureRegistrar(
    private val store: CaptureStore,
    private val photos: PhotoGateway,
    private val newCaptureId: () -> String = { UUID.randomUUID().toString() },
    private val now: () -> Long = System::currentTimeMillis,
    private val keepLocalCopy: () -> Boolean = { false },
    /** D56. Names a coordinate pair when the user typed no place; [PlaceNamer.None] is fine. */
    private val places: PlaceNamer = PlaceNamer.None,
) {

    sealed interface RegisterResult {
        data class Registered(
            val speciesId: String,
            val captureId: String,
            /** True when this capture unlocked the species — the reveal's trigger (M09). */
            val isFirst: Boolean,
            val personalBest: Int? = null,
        ) : RegisterResult

        /** The photo could not be turned into a thumbnail; nothing was written. */
        data class ThumbnailFailed(val photoUri: String) : RegisterResult

        /**
         * D60: a sighting is a time *and a place*. Nothing was typed and the photograph carries
         * no coordinates, so nothing was written — and the grant taken for the attempt was
         * handed back.
         */
        data object PlaceMissing : RegisterResult
    }

    /** All resolver calls, EXIF reads and file writes run off the caller's UI thread. */
    suspend fun register(
        speciesId: String,
        photoUri: String?,
        note: String? = null,
        place: PlaceAnswer? = null,
        metadata: SightingMetadata = SightingMetadata(),
    ): RegisterResult = withContext(Dispatchers.IO) {
        val id: String
        val photo: PhotoReference?
        val facts: ExifFacts
        if (photoUri == null) {
            if (place?.label.isNullOrBlank()) return@withContext RegisterResult.PlaceMissing
            id = newCaptureId()
            facts = ExifFacts.None
            photo = null
        } else {
            val alreadyReferenced = store.captureCountForUri(photoUri) > 0
            val persisted = photos.persistGrant(photoUri)
            facts = photos.readExif(photoUri)
            if (place?.label.isNullOrBlank() && Coordinates.from(facts.lat, facts.lng) == null) {
                if (persisted && !alreadyReferenced) photos.releaseGrant(photoUri)
                return@withContext RegisterResult.PlaceMissing
            }
            id = newCaptureId()
            val thumb = photos.writeThumbnail(id, photoUri)
            if (thumb == null) {
                if (persisted && !alreadyReferenced) photos.releaseGrant(photoUri)
                return@withContext RegisterResult.ThumbnailFailed(photoUri)
            }
            val copy = if (keepLocalCopy()) photos.writeLocalCopy(id, photoUri) else null
            photo = PhotoReference(photoUri, thumb, copy)
        }

        val registeredAt = now()
        val gps = Coordinates.from(facts.lat, facts.lng)
        val capture = Capture(
            id = id,
            speciesId = speciesId,
            photo = photo,
            takenAt = takenAtOrFallback(facts, registeredAt),
            coordinates = gps ?: Coordinates.from(place?.lat, place?.lng),
            locationLabel = place?.label ?: gps?.let { nameFor(it) },
            note = note,
            createdAt = registeredAt,
            metadata = if (photo == null) metadata.copy(rating = null, framing = null) else metadata,
        )
        val plan = planRegistration(capture, store.entryOnce(speciesId))
        val best = capture.ratingHalfStars?.takeUnless { plan.isFirst }?.let { rating ->
            val previous = store.capturesForSpecies(speciesId)
                .filter { it.photoUri != null }.mapNotNull { it.ratingHalfStars }.maxOrNull()
            rating.takeIf { previous != null && rating > previous }
        }
        store.applyRegistration(plan)
        RegisterResult.Registered(speciesId, id, plan.isFirst, best)
    }

    private suspend fun nameFor(point: Coordinates): String? =
        withTimeoutOrNull(3_000L) { places.nameFor(point.lat, point.lng) }

    suspend fun releaseUnusedGrant(uri: String) = withContext(Dispatchers.IO) {
        if (store.captureCountForUri(uri) == 0) photos.releaseGrant(uri)
    }

    suspend fun setCover(speciesId: String, choice: CoverChoice) {
        val id = (choice as? CoverChoice.Sighting)?.captureId
        if (id != null) {
            val capture = store.captureOnce(id) ?: return
            if (capture.speciesId != speciesId || capture.thumbPath == null) return
        }
        store.setCover(speciesId, choice != CoverChoice.Sketch, id)
    }

    /**
     * S07. Removes the reference, the thumbnail and any local copy, and — only when the last
     * capture goes — the entry. The gallery photo is never touched, and the grant is released
     * only when no other capture still needs it.
     */
    suspend fun deleteCapture(captureId: String): CaptureDeletionPlan? = withContext(Dispatchers.IO) {
        val capture = store.captureOnce(captureId) ?: return@withContext null
        val plan = planCaptureDeletion(
            capture = capture,
            speciesCaptures = store.capturesForSpecies(capture.speciesId),
            // Never asked for a photoless capture: the count is keyed on a URI, and a null
            // matches no row in SQL, so the answer would be a meaningless zero.
            uriReferenceCount = capture.photoUri?.let { store.captureCountForUri(it) } ?: 0,
        )
        store.applyDeletion(plan)
        plan.filesToDelete.forEach(photos::deleteOwnedFile)
        plan.releaseUri?.let(photos::releaseGrant)
        plan
    }

    /**
     * D61. Drops the photograph from a capture and keeps the sighting: the row stays with its
     * date, place and note, the species stays caught, and the gallery photo is never touched.
     * Returns null for an unknown capture, and a no-op plan for one that already had no photo.
     */
    suspend fun unlinkPhoto(captureId: String): PhotoUnlinkPlan? = withContext(Dispatchers.IO) {
        val capture = store.captureOnce(captureId) ?: return@withContext null
        val plan = planPhotoUnlink(
            capture = capture,
            uriReferenceCount = capture.photoUri?.let { store.captureCountForUri(it) } ?: 0,
        )
        if (plan.isNoOp) return@withContext plan
        store.clearCaptureReference(captureId)
        plan.filesToDelete.forEach(photos::deleteOwnedFile)
        plan.releaseUri?.let(photos::releaseGrant)
        plan
    }

    /**
     * 4.2's re-link: the user points a broken capture at a photo that still exists. The
     * capture keeps its id, its date and its note — only the reference and the thumbnail
     * change, so nothing about the catch moves.
     */
    suspend fun relink(captureId: String, newPhotoUri: String): Boolean = withContext(Dispatchers.IO) {
        val capture = store.captureOnce(captureId) ?: return@withContext false
        val alreadyReferenced = store.captureCountForUri(newPhotoUri) > 0
        val grantPersisted = photos.persistGrant(newPhotoUri)
        val thumbPath = photos.writeThumbnail(captureId, newPhotoUri)
        if (thumbPath == null) {
            // The old reference is still the best thing we have; leave it, and hand back the
            // grant we took only for this attempt.
            if (grantPersisted && !alreadyReferenced) photos.releaseGrant(newPhotoUri)
            return@withContext false
        }
        val plan = planRelink(
            capture = capture,
            newPhotoUri = newPhotoUri,
            uriReferenceCount = capture.photoUri?.let { store.captureCountForUri(it) } ?: 0,
        )
        store.updateCaptureReference(captureId, plan.newPhotoUri, thumbPath)
        plan.releaseUri?.let(photos::releaseGrant)
        // D67: a sighting that never got its place can take it from the photo it is now
        // linked to. A typed label stays; coordinates the row already has stay.
        val facts = photos.readExif(newPhotoUri)
        val label = if (capture.locationLabel == null) {
            Coordinates.from(facts.lat, facts.lng)?.let { nameFor(it) }
        } else null
        planPlaceBackfill(capture, facts, label)?.let { store.applyPlaceBackfill(it) }
        true
    }

    fun resolve(capture: Capture): PhotoRef = photos.resolve(capture.photoUri, capture.localCopyPath)
}
