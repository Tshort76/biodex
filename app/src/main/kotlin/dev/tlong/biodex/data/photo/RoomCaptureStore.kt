package dev.tlong.biodex.data.photo

import dev.tlong.biodex.domain.PhotoFraming
import androidx.room.withTransaction
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.db.EntryEntity
import dev.tlong.biodex.data.repo.toDomain
import dev.tlong.biodex.data.repo.validatedCapture
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Entry
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.SightingSex
import kotlinx.coroutines.flow.first

class RoomCaptureStore(private val db: AppDatabase) : CaptureStore {
    override suspend fun entryOnce(speciesId: String): Entry? =
        db.entryDao().entryOnce(speciesId)?.let {
            Entry(
                speciesId = it.speciesId,
                caughtAt = it.caughtAt,
                favoriteCaptureId = it.favoriteCaptureId,
                captureCount = db.captureDao().countForSpecies(speciesId),
                preferOwnPhoto = it.preferOwnPhoto,
            )
        }

    override suspend fun captureOnce(captureId: String): Capture? =
        db.captureDao().captureOnce(captureId)?.toDomain()

    override suspend fun capturesForSpecies(speciesId: String): List<Capture> =
        db.captureDao().observeCaptures(speciesId).first().map { it.toDomain() }

    override suspend fun captureCountForUri(photoUri: String): Int =
        db.captureDao().countForUri(photoUri)

    override suspend fun applyRegistration(plan: RegistrationPlan) {
        db.withTransaction {
            // The entry goes in first: `captures` has no FK to `entries`, but writing the
            // capture first would leave a window where the species reads as uncaught.
            val entryDao = db.entryDao()
            plan.newEntry?.takeIf { entryDao.entryOnce(it.speciesId) == null }?.let {
                entryDao.upsert(
                    EntryEntity(
                        speciesId = it.speciesId,
                        caughtAt = it.caughtAt,
                        favoriteCaptureId = it.favoriteCaptureId,
                        preferOwnPhoto = it.preferOwnPhoto,
                    ),
                )
            }
            db.captureDao().insert(db.validatedCapture(plan.capture))
            // D75: a photo taken earlier than the first one moves the caught date back.
            entryDao.syncCaughtAt(plan.capture.speciesId)
        }
    }

    override suspend fun applyDeletion(plan: CaptureDeletionPlan) {
        db.withTransaction {
            db.entryDao().clearCoverIfSelected(plan.captureId)
            db.captureDao().deleteById(plan.captureId)
            if (plan.deleteEntry) {
                db.entryDao().deleteBySpeciesId(plan.speciesId)
            } else {
                db.entryDao().syncCaughtAt(plan.speciesId)
            }
        }
    }

    override suspend fun setCover(speciesId: String, preferOwnPhoto: Boolean, captureId: String?) {
        db.entryDao().setCover(speciesId, preferOwnPhoto, captureId)
    }

    override suspend fun updateCaptureReference(
        captureId: String,
        photoUri: String,
        thumbPath: String,
    ) {
        db.captureDao().updateReference(captureId, photoUri, thumbPath)
    }

    override suspend fun setShiny(captureId: String, shiny: Boolean) {
        db.captureDao().setShiny(captureId, shiny)
    }

    override suspend fun setCaptureSex(captureId: String, sex: SightingSex?) {
        db.captureDao().setSex(captureId, sex?.name)
    }

    override suspend fun setCaptureInsectStage(captureId: String, stage: InsectStage?) {
        db.captureDao().setInsectStage(captureId, stage?.name)
    }

    override suspend fun setFraming(captureId: String, framing: PhotoFraming?) {
        db.captureDao().setFraming(captureId, framing?.encode())
    }

    override suspend fun setCaptureRating(captureId: String, rating: PhotoRating) {
        db.captureDao().setRating(captureId, rating.halfStars)
    }

    override suspend fun clearCaptureReference(captureId: String) {
        db.withTransaction {
            db.entryDao().clearCoverIfSelected(captureId)
            db.captureDao().clearReference(captureId)
        }
    }

    override suspend fun applyPlaceBackfill(plan: PlaceBackfillPlan) {
        db.captureDao().fillPlace(plan.captureId, plan.lat, plan.lng, plan.locationLabel)
    }
}
