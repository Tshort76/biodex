package dev.tlong.biodex.ui.photoviewer

import dev.tlong.biodex.data.photo.ownedFileModel
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.domain.TaxClass
import java.io.File

/** Only a failed decode advances to the next source. No gallery probe during normal viewing. */
internal fun viewingSources(capture: Capture, filesDir: File): List<String> {
    val photo = capture.photo ?: return emptyList()
    return listOfNotNull(
        ownedFileModel(filesDir, photo.thumbPath),
        ownedFileModel(filesDir, photo.localCopyPath),
        photo.uri.takeIf { it.startsWith("content://") },
    ).distinct()
}

/** The full-screen gallery prioritizes detail over the offline-first sighting preview. */
internal fun gallerySources(capture: Capture, filesDir: File): List<String> =
    viewingSources(capture, filesDir).reversed()

data class PhotoViewerUiState(
    val capture: Capture? = null,
    val speciesName: String = "",
    val speciesId: String? = null,
    /** S07's warning: deleting this photo reverts the species to uncaught. */
    val isLastCapture: Boolean = false,
    val loading: Boolean = true,
    val canEditSex: Boolean = false,
    val tracksInsectStage: Boolean = false,
) {
    /** D61. False for a sighting whose photograph was unlinked: no frame, no unlink. */
    val hasPhoto: Boolean get() = capture?.photoUri != null

    val missing: Boolean get() = !loading && capture == null
}

internal fun photoViewerUiState(
    capture: Capture,
    detail: SpeciesDetail?,
    captureCount: Int,
): PhotoViewerUiState = PhotoViewerUiState(
    capture = capture,
    speciesName = detail?.summary?.commonName.orEmpty(),
    speciesId = capture.speciesId,
    isLastCapture = captureCount == 1,
    loading = false,
    canEditSex = detail?.summary?.kingdom == Kingdom.ANIMAL,
    tracksInsectStage = detail?.summary?.taxClass == TaxClass.INSECT,
)
