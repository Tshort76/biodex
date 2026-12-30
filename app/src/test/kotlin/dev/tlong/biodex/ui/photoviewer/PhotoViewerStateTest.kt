package dev.tlong.biodex.ui.photoviewer

import java.io.File
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.PhotoReference
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.domain.TaxClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoViewerStateTest {

    private val capture = Capture(
        id = "cap-1",
        speciesId = "western-screech-owl",
        photo = PhotoReference("content://media/1", "thumbnails/cap-1.jpg"),
        takenAt = 1L,
        createdAt = 1L,
    )

    private val detail = SpeciesDetail(
        summary = SpeciesSummary(
            id = "western-screech-owl",
            regionId = "pacific",
            dexNumber = 21,
            source = SpeciesSource.CURATED,
            detailsPending = false,
            commonName = "Western Screech-Owl",
            scientificName = "Megascops kennicottii",
            taxClass = TaxClass.BIRD,
            kingdom = Kingdom.ANIMAL,
            silhouetteRes = "sil_bird",
            ecosystemIds = emptyList(),
            caughtAt = 1L,
            thumbPath = "thumbnails/cap-1.jpg",
            captureCount = 1,
        ),
        habitatText = null,
        description = null,
        imageUrl = null,
        infoUrl = null,
        imageAttribution = null,
        userEditedFields = emptyList(),
    )

    @Test
    fun `animal sightings offer sex editing without a catalogue hint`() {
        assertNull(detail.summary.sexingHint)
        assertTrue(photoViewerUiState(capture, detail, 1).canEditSex)

        val fungus = detail.copy(summary = detail.summary.copy(kingdom = Kingdom.FUNGUS, taxClass = TaxClass.MUSHROOM))
        assertFalse(photoViewerUiState(capture, fungus, 1).canEditSex)
    }

    private val files = File("/files")

    @Test fun galleryTriesOriginalThenLocalCopyThenThumbnail() {
        val local = capture.copy(photo = capture.photo!!.copy(localCopyPath = "photos/cap-1.jpg"))
        assertEquals(
            listOf("content://media/1", "file:///files/photos/cap-1.jpg", "file:///files/thumbnails/cap-1.jpg"),
            gallerySources(local, files),
        )
        assertTrue(gallerySources(capture.copy(photo = null), files).isEmpty())
    }

    @Test fun savedImageLeadsEvenWithAnOriginalAvailable() {
        val local = capture.copy(photo = capture.photo!!.copy(localCopyPath = "photos/cap-1.jpg"))
        assertEquals(
            listOf("file:///files/thumbnails/cap-1.jpg", "file:///files/photos/cap-1.jpg", "content://media/1"),
            viewingSources(local, files),
        )
    }

    @Test fun viewingStartsOfflineRegardlessOfGalleryAccess() {
        val missing = capture.copy(photo = capture.photo!!.copy(uri = "content://missing"))
        assertEquals("file:///files/thumbnails/cap-1.jpg", viewingSources(missing, files).first())
        assertEquals(viewingSources(capture, files).first(), viewingSources(missing, files).first())
    }

    @Test fun incompleteRestoreCanStillUseOriginal() {
        val restored = capture.copy(photo = capture.photo!!.copy(thumbPath = null))
        assertEquals(listOf("content://media/1"), viewingSources(restored, files))
    }

    @Test
    fun `deleting the only capture is flagged so the warning can say so (S07)`() {
        assertTrue(photoViewerUiState(capture, detail, 1).isLastCapture)
        assertFalse(photoViewerUiState(capture, detail, 3).isLastCapture)
    }
}
