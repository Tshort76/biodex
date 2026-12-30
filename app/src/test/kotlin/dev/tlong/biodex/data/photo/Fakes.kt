package dev.tlong.biodex.data.photo

import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Coordinates
import dev.tlong.biodex.domain.Entry
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.PhotoReference
import dev.tlong.biodex.domain.SightingSex

/**
 * In-memory stand-ins for Room and for Android, so the whole core loop — register, delete,
 * favourite, re-link — runs in the JVM suite. The fake store reproduces the one piece of Room
 * behaviour the invariants depend on: the DAO's favorite-then-earliest thumbnail fallback.
 */
class FakeCaptureStore : CaptureStore {

    val captures = mutableMapOf<String, Capture>()
    val entries = mutableMapOf<String, Entry>()

    override suspend fun entryOnce(speciesId: String): Entry? = entries[speciesId]?.copy(
        captureCount = captures.values.count { it.speciesId == speciesId },
    )

    override suspend fun captureOnce(captureId: String): Capture? = captures[captureId]

    override suspend fun capturesForSpecies(speciesId: String): List<Capture> =
        captures.values.filter { it.speciesId == speciesId }.sortedBy { it.createdAt }

    override suspend fun captureCountForUri(photoUri: String): Int =
        captures.values.count { it.photoUri == photoUri }

    override suspend fun applyRegistration(plan: RegistrationPlan) {
        plan.newEntry?.let { entries[it.speciesId] = it }
        captures[plan.capture.id] = plan.capture
        syncCaughtAt(plan.capture.speciesId)
    }

    /** `SYNC_CAUGHT_AT_SQL`, in memory (D75). */
    private fun syncCaughtAt(speciesId: String) {
        val earliest = captures.values.filter { it.speciesId == speciesId }.minOfOrNull { it.takenAt } ?: return
        entries[speciesId]?.let { entries[speciesId] = it.copy(caughtAt = earliest) }
    }

    override suspend fun applyDeletion(plan: CaptureDeletionPlan) {
        if (entries[plan.speciesId]?.favoriteCaptureId == plan.captureId) {
            entries[plan.speciesId] = entries.getValue(plan.speciesId).copy(favoriteCaptureId = null)
        }
        captures.remove(plan.captureId)
        if (plan.deleteEntry) entries.remove(plan.speciesId) else syncCaughtAt(plan.speciesId)
    }

    override suspend fun setCover(speciesId: String, preferOwnPhoto: Boolean, captureId: String?) {
        entries[speciesId] = entries.getValue(speciesId).copy(
            preferOwnPhoto = preferOwnPhoto, favoriteCaptureId = captureId,
        )
    }

    override suspend fun setShiny(captureId: String, shiny: Boolean) {
        val row = captures.getValue(captureId)
        captures[captureId] = row.copy(metadata = row.metadata.copy(shiny = shiny))
    }

    override suspend fun setCaptureSex(captureId: String, sex: SightingSex?) {
        val row = captures.getValue(captureId)
        captures[captureId] = row.copy(metadata = row.metadata.copy(sex = sex))
    }

    override suspend fun setCaptureInsectStage(captureId: String, stage: InsectStage?) {
        val row = captures.getValue(captureId)
        captures[captureId] = row.copy(metadata = row.metadata.copy(insectStage = stage))
    }

    override suspend fun setFraming(captureId: String, framing: PhotoFraming?) {
        val row = captures.getValue(captureId)
        captures[captureId] = row.copy(metadata = row.metadata.copy(framing = framing))
    }

    override suspend fun setCaptureRating(captureId: String, rating: PhotoRating) {
        val row = captures.getValue(captureId)
        captures[captureId] = row.copy(metadata = row.metadata.copy(rating = rating))
    }

    override suspend fun updateCaptureReference(
        captureId: String,
        photoUri: String,
        thumbPath: String,
    ) {
        captures[captureId] = captures.getValue(captureId)
            .copy(photo = PhotoReference(photoUri, thumbPath, captures.getValue(captureId).localCopyPath))
    }

    override suspend fun clearCaptureReference(captureId: String) {
        val row = captures.getValue(captureId)
        if (entries[row.speciesId]?.favoriteCaptureId == captureId) {
            entries[row.speciesId] = entries.getValue(row.speciesId).copy(favoriteCaptureId = null)
        }
        captures[captureId] = row.copy(photo = null, metadata = row.metadata.copy(framing = null))
    }

    override suspend fun applyPlaceBackfill(plan: PlaceBackfillPlan) {
        val c = captures.getValue(plan.captureId)
        captures[plan.captureId] = c.copy(
            coordinates = Coordinates(plan.lat, plan.lng),
            locationLabel = c.locationLabel ?: plan.locationLabel,
        )
    }

    /** What the grid would render for a species — the DAO's COALESCE, in Kotlin. */
    fun renderedThumbPath(speciesId: String): String? {
        val entry = entries[speciesId] ?: return null
        val mine = captures.values.filter { it.speciesId == speciesId }
        return mine.firstOrNull { it.id == entry.favoriteCaptureId }?.thumbPath
            ?: mine.filter { it.thumbPath != null }.sortedWith(
                compareByDescending<Capture> { it.ratingHalfStars }.thenBy { it.createdAt }.thenBy { it.id },
            ).firstOrNull()?.thumbPath
    }
}

class FakePhotoGateway(
    var thumbnailWorks: Boolean = true,
    var grantPersists: Boolean = true,
    /**
     * Coordinates by default rather than [ExifFacts.None]: D60 refuses a registration with no
     * place, and most tests here are about something else. A test about the place itself sets
     * this explicitly.
     */
    var exif: ExifFacts = ExifFacts(lat = 37.8, lng = -122.3),
    var grantCount: Int = 3,
    var resolveResult: PhotoRef? = null,
) : PhotoGateway {

    val persisted = mutableListOf<String>()
    val released = mutableListOf<String>()
    val deletedFiles = mutableListOf<String>()
    val writtenThumbnails = mutableListOf<String>()
    var localCopiesWritten = 0

    override fun persistGrant(uri: String): Boolean {
        if (grantPersists) persisted += uri
        return grantPersists
    }

    override fun releaseGrant(uri: String) {
        released += uri
    }

    override fun persistedGrantCount(): Int = grantCount

    val exifReads = mutableListOf<String>()

    override fun readExif(uri: String): ExifFacts {
        exifReads += uri
        return exif
    }

    override fun writeThumbnail(captureId: String, uri: String): String? =
        if (thumbnailWorks) {
            thumbnailRelativePath(captureId).also { writtenThumbnails += it }
        } else {
            null
        }

    override fun writeLocalCopy(captureId: String, uri: String): String? {
        localCopiesWritten++
        return localCopyRelativePath(captureId)
    }

    override fun deleteOwnedFile(relativePath: String) {
        deletedFiles += relativePath
    }

    override fun resolve(photoUri: String?, localCopyPath: String?): PhotoRef =
        resolveResult ?: resolvePhotoRef(photoUri, localCopyPath) { null }

    override fun displayName(uri: String): String? = uri.substringAfterLast('/')
}
