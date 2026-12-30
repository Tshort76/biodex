package dev.tlong.biodex.ui.capture

import dev.tlong.biodex.data.photo.CaptureRegistrar
import dev.tlong.biodex.data.photo.ExifFacts
import dev.tlong.biodex.data.photo.FakeCaptureStore
import dev.tlong.biodex.data.photo.FakePhotoGateway
import dev.tlong.biodex.data.place.PlaceGazetteer
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.SightingMetadata
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureWorkflowTest {
    private val store = FakeCaptureStore()
    private val gateway = FakePhotoGateway()
    private val registrar = CaptureRegistrar(store, gateway)
    private val photo = PickedPhoto("content://gallery/1")
    private val metadata = SightingMetadata(insectStage = InsectStage.ADULT, rating = PhotoRating.from(5))
    private var placeLoads = 0

    private fun exercise(test: suspend CaptureWorkflow.() -> Unit) = runBlocking {
        val scope = CoroutineScope(coroutineContext + kotlinx.coroutines.Job())
        try {
            val workflow = CaptureWorkflow(scope, registrar, PlaceGazetteer {
                placeLoads++
                emptyList()
            }, flowOf(emptyList()))
            workflow.prompt.launchIn(scope)
            withTimeout(5_000) { workflow.test() }
        } finally {
            scope.cancel()
        }
    }

    @Test fun gpsSkipsSearchAndDuplicateTapsSaveOnce() = exercise {
        val saved = CompletableDeferred<Unit>()
        repeat(2) {
            register(photo, "monarch", metadata, { true }, { saved.complete(Unit) }, { error("Unreadable") })
        }
        saved.await()
        assertEquals(0, placeLoads)
        assertEquals(metadata, store.captures.values.single().metadata)
    }

    @Test fun missingExifAtWriteTimeResumesWithTheSameRatingAndStage() = exercise {
        gateway.exif = ExifFacts.None
        val saved = CompletableDeferred<Unit>()
        register(photo, "monarch", metadata, { true }, { saved.complete(Unit) }, { error("Unreadable") })
        prompt.first { it != null }
        submit("Valley")
        saved.await()
        val row = store.captures.values.single()
        assertEquals("Valley", row.locationLabel)
        assertEquals(metadata, row.metadata)
    }

    @Test fun cancellationLeavesIdentifyPhotoAvailableForRetry() = exercise {
        withPlace(photo, { false }) { error("Cancelled") }
        prompt.first { it != null }
        cancel(releasePhoto = false)
        assertTrue(gateway.released.isEmpty())
        assertTrue(store.captures.isEmpty())
        val resumed = CompletableDeferred<Unit>()
        withPlace(photo, { true }) { resumed.complete(Unit) }
        resumed.await()
    }
}
