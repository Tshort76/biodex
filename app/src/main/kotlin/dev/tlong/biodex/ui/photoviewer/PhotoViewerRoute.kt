package dev.tlong.biodex.ui.photoviewer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tlong.biodex.appContainer

@Composable
internal fun PhotoViewerRoute(
    captureId: String,
    onRemoval: (String, Removal) -> Unit,
    onSightingViewed: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val container = context.appContainer
    val viewModel: PhotoViewerViewModel = viewModel(
        key = captureId,
        factory = PhotoViewerViewModel.factory(container, captureId),
    )
    val pages by viewModel.sightings.collectAsStateWithLifecycle()
    val captures = pages?.captures.orEmpty()
    val filesDir = container.appContext.filesDir.absolutePath
    if (captures.isEmpty()) {
        SightingPage(
            state = PhotoViewerUiState(loading = pages == null),
            viewModel = viewModel,
            filesDir = filesDir,
            onBack = onBack,
            onRemoval = onRemoval,
        )
        return
    }

    val pager = rememberPagerState(initialPage = captures.indexOfFirst { it.id == captureId }.coerceAtLeast(0)) {
        captures.size
    }
    val settledId = captures.getOrNull(pager.settledPage)?.id
    LaunchedEffect(settledId) { settledId?.let(onSightingViewed) }
    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxSize(),
        key = { captures[it].id },
    ) { page ->
        SightingPage(
            state = photoViewerUiState(captures[page], pages?.detail, captures.size),
            viewModel = viewModel,
            filesDir = filesDir,
            onBack = onBack,
            onRemoval = onRemoval,
            position = if (captures.size > 1) "Sighting ${page + 1} of ${captures.size}" else null,
        )
    }
}

@Composable
private fun SightingPage(
    state: PhotoViewerUiState,
    viewModel: PhotoViewerViewModel,
    filesDir: String,
    onBack: () -> Unit,
    onRemoval: (String, Removal) -> Unit,
    position: String? = null,
) {
    val capture = state.capture
    val id = capture?.id
    var retry by remember(id) { mutableIntStateOf(0) }
    val relinkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null && id != null) viewModel.relink(id, uri.toString()) { retry++ }
    }

    PhotoViewerScreen(
        state = state,
        attempt = retry,
        filesDir = filesDir,
        sightingPosition = position,
        onBack = onBack,
        onDelete = { if (id != null) onRemoval(id, Removal.DELETE) },
        onUnlink = { if (id != null) onRemoval(id, Removal.UNLINK) },
        onRelink = {
            relinkPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onRetry = { retry++ },
        onSetShiny = { if (id != null) viewModel.setShiny(id, it) },
        onSetSex = { if (id != null) viewModel.setSex(id, it) },
        onSetInsectStage = { if (id != null) viewModel.setInsectStage(id, it) },
        onSetFraming = { if (id != null) viewModel.setFraming(id, it) },
        onSetRating = { if (id != null) viewModel.setRating(id, it) },
    )
}
