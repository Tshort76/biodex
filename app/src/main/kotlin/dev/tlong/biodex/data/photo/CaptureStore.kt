package dev.tlong.biodex.data.photo

import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Entry

/** Capture writes and grant checks. RoomCaptureStore commits each plan in one transaction. */
interface CaptureStore {

    suspend fun entryOnce(speciesId: String): Entry?

    suspend fun captureOnce(captureId: String): Capture?

    suspend fun capturesForSpecies(speciesId: String): List<Capture>

    /** How many capture rows anywhere hold this exact `photoUri` — the shared-grant check. */
    suspend fun captureCountForUri(photoUri: String): Int

    /** One transaction: insert the capture and, when it is the first, create the entry. */
    suspend fun applyRegistration(plan: RegistrationPlan)

    /**
     * One transaction, in this order: clear a matching cover selection, delete the capture, and drop
     * the entry when nothing is left. File deletion and grant release happen outside it.
     */
    suspend fun applyDeletion(plan: CaptureDeletionPlan)

    suspend fun setCover(speciesId: String, preferOwnPhoto: Boolean, captureId: String?)

    suspend fun setShiny(captureId: String, shiny: Boolean)
    suspend fun setCaptureSex(captureId: String, sex: SightingSex?)
    suspend fun setCaptureInsectStage(captureId: String, stage: InsectStage?)
    suspend fun setFraming(captureId: String, framing: PhotoFraming?)
    suspend fun setCaptureRating(captureId: String, rating: PhotoRating)

    suspend fun updateCaptureReference(captureId: String, photoUri: String, thumbPath: String)

    /** D61. Nulls the reference, the thumbnail framing and any local copy. */
    suspend fun clearCaptureReference(captureId: String)

    /** D67. A re-link's place fill: coordinates, and a label only where the row had none. */
    suspend fun applyPlaceBackfill(plan: PlaceBackfillPlan)
}
