package dev.tlong.biodex.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.photo.ownedFileModel
import dev.tlong.biodex.data.usage.Action
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.ui.common.captureNote
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.ui.capture.PhotoRatingDialog
import dev.tlong.biodex.ui.capture.PlacePromptDialog
import dev.tlong.biodex.ui.capture.rememberCaptureFeedback
import dev.tlong.biodex.ui.capture.rememberGalleryPicker
import dev.tlong.biodex.ui.common.InsectStagePicker
import dev.tlong.biodex.ui.common.SightingSexPicker
import dev.tlong.biodex.ui.common.TileState
import dev.tlong.biodex.ui.common.tileStateFor
import dev.tlong.biodex.ui.common.TileImage
import dev.tlong.biodex.ui.common.tileImageSources
import dev.tlong.biodex.ui.reveal.RevealContent
import dev.tlong.biodex.ui.reveal.UnlockRevealOverlay
import dev.tlong.biodex.ui.theme.DexTheme
import kotlinx.coroutines.delay

@Composable
fun EntryDetailRoute(
    speciesId: String,
    justUnlocked: Boolean,
    /** D77: the reveal is for a capture made elsewhere, so dismissing it goes home. */
    homeAfterReveal: Boolean = false,
    /** D76: arrived from "Yes — register my photo", so the picker opens straight away. */
    startCapture: Boolean = false,
    onBack: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onOpenNearest: () -> Unit,
    onBackfillReady: (draftId: String) -> Unit,
    /**
     * D77: a Capture! made here is done with this screen — the user came to it to capture —
     * so the route returns to the grid, scrolled to this species. [note] is what to say there.
     */
    onCaptured: (note: String?) -> Unit = {},
    owner: ViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current),
    active: Boolean = true,
    onLock: (Boolean) -> Unit = {},
) {
    val container = LocalContext.current.appContainer
    val viewModel: EntryDetailViewModel = viewModel(
        viewModelStoreOwner = owner,
        key = speciesId,
        factory = EntryDetailViewModel.factory(container, speciesId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // The reveal is a one-shot moment, not a property of the destination: `rememberSaveable`
    // is what stops a rotation or a process death replaying it (6.1's route argument stays
    // true for the life of the back-stack entry).
    var revealPending by rememberSaveable(speciesId) { mutableStateOf(justUnlocked) }
    // Set when the reveal on screen is this screen's own Capture!, so dismissing it goes home.
    var goHomeAfterReveal by rememberSaveable(speciesId) { mutableStateOf(homeAfterReveal) }

    // D76. Capture! runs here: pick, the place prompt if the photo has none, the write, and
    // then the same reveal or "+1" this screen shows after a registration made elsewhere.
    val saved = rememberCaptureFeedback()
    val capture = rememberGalleryPicker(onPicked = viewModel::onPhotoPicked)
    val placePrompt by viewModel.workflow.prompt.collectAsStateWithLifecycle()
    val sightingPrompt by viewModel.sightingPrompt.collectAsStateWithLifecycle()
    var captureStarted by rememberSaveable(speciesId) { mutableStateOf(false) }
    LaunchedEffect(speciesId) {
        if (startCapture && !captureStarted) {
            captureStarted = true
            capture()
        }
    }

    // M20's trigger. The ViewModel decides whether a lookup is owed and whether it succeeded;
    // this only routes the result, once, to the confirmation card.
    LaunchedEffect(speciesId, active) {
        if (!active) return@LaunchedEffect
        viewModel.onOpened()
        viewModel.backfillEvents.collect { draftId -> onBackfillReady(draftId) }
    }

    // A note that shows for a moment and goes — today only a photo that could not be read,
    // since a successful capture leaves this screen (D77).
    var chip by rememberSaveable(speciesId) { mutableStateOf<String?>(null) }
    LaunchedEffect(chip) {
        if (chip != null) {
            delay(PHOTO_ADDED_TOAST_MS)
            chip = null
        }
    }
    LaunchedEffect(speciesId) {
        viewModel.captureEvents.collect { event ->
            when (event) {
                is CaptureEvent.Captured -> {
                    saved()
                    if (event.isFirst) {
                        revealPending = true
                        goHomeAfterReveal = true
                    } else {
                        onCaptured(captureNote(event.personalBest))
                    }
                }
                CaptureEvent.Unreadable -> {
                    container.usage.record(Action.CAPTURE_ABANDONED)
                    chip = "That photo could not be read — nothing was saved"
                }
            }
        }
    }
    sightingPrompt?.let { prompt ->
        val picked = prompt.photo
        var sex by rememberSaveable(picked.uri) { mutableStateOf<SightingSex?>(null) }
        var insectStage by rememberSaveable(picked.uri) { mutableStateOf<InsectStage?>(null) }
        PhotoRatingDialog(
            photoUri = picked.uri,
            onDismiss = {
                container.usage.record(Action.CAPTURE_ABANDONED)
                viewModel.onSightingPromptDismissed()
            },
            onSave = { rating, framing ->
                viewModel.onSightingSelected(SightingMetadata(sex, insectStage, PhotoRating.from(rating), framing))
            },
        ) {
            if (prompt.tracksInsectStage) InsectStagePicker(insectStage, onSelect = { insectStage = it })
            if (prompt.tracksSex) SightingSexPicker(sex, onSelect = { sex = it })
        }
    }
    placePrompt?.let { place ->
        PlacePromptDialog(
            place = place,
            onQueryChange = viewModel.workflow::search,
            onPlaceEntered = viewModel.workflow::submit,
            onDismiss = {
                container.usage.record(Action.CAPTURE_ABANDONED)
                viewModel.workflow.cancel(releasePhoto = true)
            },
        )
    }

    val busy by viewModel.workflow.busy.collectAsStateWithLifecycle(initialValue = false)
    val locked = revealPending || sightingPrompt != null || busy
    SideEffect { if (active) onLock(locked) }
    Box {
        EntryDetailScreen(
            state = state,
            filesDir = container.appContext.filesDir.absolutePath,
            onBack = onBack,
            onCapture = { if (!locked) capture() },
            onOpenPhoto = onOpenPhoto,
            onOpenNearest = onOpenNearest,
            onTrackSex = { container.settings.trackSex(speciesId, it) },
            onChooseCover = viewModel::onChooseCover,
        )
        val detail = state.detail
        if (revealPending && detail != null) {
            val sketch = tileImageSources(detail.summary).filterIsInstance<TileImage.Sketch>().firstOrNull()
            UnlockRevealOverlay(
                content = RevealContent(
                    commonName = detail.summary.commonName,
                    displayNumber = detail.summary.displayNumber,
                    scientificName = detail.summary.scientificName,
                    taxClass = detail.summary.taxClass,
                    kingdom = detail.summary.kingdom,
                    silhouetteRes = detail.summary.silhouetteRes,
                    thumbnailModel = sketch?.asset ?: ownedFileModel(
                        container.appContext.filesDir,
                        state.captures.firstOrNull()?.thumbPath,
                    ),
                    isSketch = sketch != null,
                    framing = if (sketch == null) state.captures.firstOrNull()?.metadata?.framing else null,
                    leafMark = tileStateFor(detail.summary) == TileState.CAUGHT_NO_OWN_PHOTO,
                    caughtCount = state.caughtCount,
                    totalCount = state.totalCount,
                    whereAndWhen = state.captures.firstOrNull()?.let {
                        listOfNotNull(
                            formatCaughtDate(it.takenAt),
                            sightingPlace(it),
                        ).joinToString(" · ")
                    },
                ),
                onDismiss = {
                    revealPending = false
                    if (goHomeAfterReveal) onCaptured(null)
                },
            )
        }
        val chipText = chip
        if (chipText != null && !revealPending) {
            Text(
                text = chipText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = DexTheme.colors.accent,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(DexTheme.colors.accentSoft)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}

/** Long enough to read, short enough not to be in the way (DESIGN.md §4's "brief"). */
private const val PHOTO_ADDED_TOAST_MS = 1_800L
