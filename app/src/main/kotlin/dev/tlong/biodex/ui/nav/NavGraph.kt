package dev.tlong.biodex.ui.nav

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import dev.tlong.biodex.ui.photoviewer.PendingRemovals
import dev.tlong.biodex.ui.photoviewer.RemovalNotice
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.usage.Action
import dev.tlong.biodex.ui.addspecies.ConfirmSpeciesRoute
import dev.tlong.biodex.ui.addspecies.DraftPhoto
import dev.tlong.biodex.ui.capture.PickedPhoto
import dev.tlong.biodex.ui.common.captureNote
import dev.tlong.biodex.ui.capture.rememberCaptureFeedback
import dev.tlong.biodex.ui.capture.rememberGalleryPicker
import dev.tlong.biodex.ui.detail.EntryDetailRoute
import dev.tlong.biodex.ui.detail.SpeciesPager
import dev.tlong.biodex.ui.grid.DexGridRoute
import dev.tlong.biodex.ui.identify.IdentifyRoute
import dev.tlong.biodex.ui.nearest.NearestRoute
import dev.tlong.biodex.ui.photoviewer.PhotoViewerRoute
import dev.tlong.biodex.ui.settings.LicensesRoute
import dev.tlong.biodex.ui.settings.SettingsRoute
import dev.tlong.biodex.ui.stats.StatsRoute
import dev.tlong.biodex.ui.theme.DexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Routes (ARCHITECTURE.md 6.1). Type-safe serializable route objects, no string
// templates. The Unlock Reveal is deliberately NOT a route: it is a full-screen
// overlay that EntryDetail shows when navigated with justUnlocked = true.
// ---------------------------------------------------------------------------

/** D77: the grid's saved-state keys for a return from a capture. */
private const val SCROLL_TO_KEY = "scrollToSpeciesId"
private const val NOTE_KEY = "arrivalNote"
private const val DETAIL_ORDER_KEY = "detailSpeciesOrder"

@Serializable
data object DexGrid

/**
 * [justUnlocked] plays the reveal (M09) for a first catch made on another screen, and
 * [homeAfterReveal] then returns to the grid scrolled to the species (D77), since that capture
 * is finished.
 */
@Serializable
data class EntryDetail(
    val speciesId: String,
    val justUnlocked: Boolean = false,
    val homeAfterReveal: Boolean = false,
    /** D76: open the photo picker on arrival, as "Yes — register my photo" promised. */
    val capture: Boolean = false,
    val fromGrid: Boolean = false,
)

/** D78: a photo picked from the grid's ＋ — or D83: shared in — to be named and captured. */
@Serializable
data class Identify(val photoUri: String, val displayName: String? = null, val shared: Boolean = false)

@Serializable
data class ConfirmSpecies(val draftId: String)

@Serializable
data class PhotoViewer(val captureId: String)

/**
 * D36. Opened from a species' own detail screen, anchored on that species (D87).
 */
@Serializable
data class Nearest(val speciesId: String)

@Serializable
data object Stats

@Serializable
data object Settings

/** Reached from Settings; a route rather than a dialog because the text is long. */
@Serializable
data object Licenses

@Composable
fun BioDexNavHost(
    navController: NavHostController = rememberNavController(),
    /** D83: a photo another app shared in, opened on Identify once and then [onSharedPhotoOpened]. */
    sharedPhotoUri: String? = null,
    onSharedPhotoOpened: () -> Unit = {},
) {
    val container = LocalContext.current.appContainer
    UsageObserver(navController, container.usage)
    val removals: PendingRemovals = viewModel()
    val openPhoto: (String) -> Unit = { id ->
        removals.open(id, { container.usage.record(it) }) { navController.navigate(PhotoViewer(id)) }
    }
    val saved = rememberCaptureFeedback()
    LaunchedEffect(sharedPhotoUri) {
        val shared = sharedPhotoUri ?: return@LaunchedEffect
        // D83: the capture links the gallery's copy, like any other; the shared URI's grant
        // ends with the task. Kept only when the gallery has no match.
        val gallery = withContext(Dispatchers.IO) { container.photoGateway.galleryUriFor(shared) }
        container.usage.record(Action.CAPTURE_STARTED)
        navController.navigate(Identify(gallery ?: shared, shared = true)) { popUpTo(DexGrid) }
        onSharedPhotoOpened()
    }
    // D69: adding a species by name from the grid's search opens the lookup card with that name.
    val addSpecies = { name: String ->
        navController.navigate(ConfirmSpecies(container.addSpeciesDrafts.put(typedName = name)))
    }
    // D77: home to the grid, scrolled to the species just captured, from wherever the capture
    // was made.
    val homeTo: (String, String?) -> Unit = { speciesId: String, note: String? ->
        navController.getBackStackEntry<DexGrid>().savedStateHandle.apply {
            set(SCROLL_TO_KEY, speciesId)
            set(NOTE_KEY, note)
        }
        navController.popBackStack(DexGrid, inclusive = false)
    }
    // A first catch made off the entry screen plays its reveal there, then goes home (D77, D78).
    val revealThenHome = { speciesId: String ->
        navController.navigate(EntryDetail(speciesId, justUnlocked = true, homeAfterReveal = true)) {
            popUpTo(DexGrid)
        }
    }
    NavHost(navController = navController, startDestination = DexGrid) {
        composable<DexGrid> { backStackEntry ->
            // D77: what a capture on an entry hands back — the species to scroll to, and a note.
            val handle = backStackEntry.savedStateHandle
            val scrollTo by handle.getStateFlow<String?>(SCROLL_TO_KEY, null).collectAsState()
            val note by handle.getStateFlow<String?>(NOTE_KEY, null).collectAsState()
            // D78: the ＋ picks a photo first; the Identify screen names it.
            val pickPhoto = rememberGalleryPicker { photo ->
                navController.navigate(Identify(photo.uri, photo.displayName))
            }
            DexGridRoute(
                scrollToSpeciesId = scrollTo,
                note = note,
                onArrivalHandled = {
                    handle[SCROLL_TO_KEY] = null
                    handle[NOTE_KEY] = null
                },
                onOpenSpecies = { speciesId, visibleSpeciesIds ->
                    handle[DETAIL_ORDER_KEY] = ArrayList(visibleSpeciesIds)
                    navController.navigate(EntryDetail(speciesId, fromGrid = true))
                },
                onAddPhoto = pickPhoto,
                onAddSpecies = addSpecies,
                onOpenStats = { navController.navigate(Stats) },
                onOpenSettings = { navController.navigate(Settings) },
            )
        }
        composable<EntryDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<EntryDetail>()
            val order = if (route.fromGrid) {
                navController.getBackStackEntry<DexGrid>().savedStateHandle
                    .get<ArrayList<String>>(DETAIL_ORDER_KEY).orEmpty()
            } else emptyList()
            val index = order.indexOf(route.speciesId)
            val backfill: (String) -> Unit = { draftId ->
                navController.navigate(ConfirmSpecies(draftId)) { launchSingleTop = true }
            }
            if (index >= 0 && order.size > 1) {
                SpeciesPager(
                    order = order,
                    initialIndex = index,
                    onBack = { navController.popBackStack() },
                    onOpenPhoto = openPhoto,
                    onOpenNearest = { navController.navigate(Nearest(it)) },
                    onBackfillReady = backfill,
                    onCaptured = homeTo,
                )
            } else {
                EntryDetailRoute(
                    speciesId = route.speciesId,
                    justUnlocked = route.justUnlocked,
                    homeAfterReveal = route.homeAfterReveal,
                    startCapture = route.capture,
                    onBack = { navController.popBackStack() },
                    onOpenPhoto = openPhoto,
                    onOpenNearest = { navController.navigate(Nearest(route.speciesId)) },
                    onBackfillReady = backfill,
                    onCaptured = { homeTo(route.speciesId, it) },
                )
            }
        }
        composable<Identify> { backStackEntry ->
            val route = backStackEntry.toRoute<Identify>()
            IdentifyRoute(
                photo = PickedPhoto(route.photoUri, route.displayName, route.shared),
                onBack = { navController.popBackStack() },
                onCaptured = { speciesId, isFirst, personalBest ->
                    saved()
                    if (isFirst) revealThenHome(speciesId) else homeTo(speciesId, captureNote(personalBest))
                },
                // Q02: a name the dex lacks is added and captured with this photo in one go.
                onAdd = { add ->
                    navController.navigate(
                        ConfirmSpecies(
                            container.addSpeciesDrafts.put(
                                typedName = add.name,
                                prefetched = add.prefetched,
                                photo = DraftPhoto(add.photo.uri, add.place),
                            ),
                        ),
                    )
                },
            )
        }
        composable<ConfirmSpecies> { backStackEntry ->
            val route = backStackEntry.toRoute<ConfirmSpecies>()
            ConfirmSpeciesRoute(
                draftId = route.draftId,
                onBack = { navController.popBackStack() },
                // D69. Adding is not catching. "Not yet" is home. "Yes" is the entry, uncaught, with the
                // photo picker already open (D76); the catch plays the reveal there, and back
                // from it returns to the grid (DESIGN.md §6).
                onNotCaught = { navController.popBackStack(DexGrid, inclusive = false) },
                onCaught = { speciesId ->
                    navController.navigate(EntryDetail(speciesId = speciesId, capture = true)) {
                        popUpTo(DexGrid)
                    }
                },
                // A backfill only filled in an entry that already exists; going back to it is
                // the whole of the outcome.
                onAddedAndCaptured = { saved(); revealThenHome(it) },
                onUpdated = { navController.popBackStack() },
            )
        }
        composable<PhotoViewer> { backStackEntry ->
            val route = backStackEntry.toRoute<PhotoViewer>()
            PhotoViewerRoute(
                captureId = route.captureId,
                onSightingViewed = { id -> removals.open(id, { container.usage.record(it) }) {} },
                onRemoval = { id, action ->
                    if (navController.currentBackStackEntry == backStackEntry) {
                        removals.enqueue(id, action)
                        navController.popBackStack()
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable<Nearest> { backStackEntry ->
            NearestRoute(
                speciesId = backStackEntry.toRoute<Nearest>().speciesId,
                onBack = { navController.popBackStack() },
                // Single-top, so walking a chain of neighbours cannot stack a hundred copies
                // of this screen behind the user.
                onOpenSpecies = { speciesId ->
                    navController.navigate(EntryDetail(speciesId)) { launchSingleTop = true }
                },
            )
        }
        composable<Stats> {
            StatsRoute(
                onBack = { navController.popBackStack() },
                onOpenSpecies = { speciesId -> navController.navigate(EntryDetail(speciesId)) },
            )
        }
        composable<Settings> {
            SettingsRoute(
                onBack = { navController.popBackStack() },
                onOpenLicenses = { navController.navigate(Licenses) },
            )
        }
        composable<Licenses> { LicensesRoute(onBack = { navController.popBackStack() }) }
    }
    RemovalNotice(removals, container)
}

/**
 * What a route shows until its own slice replaces it. Nothing lands here any more: slice 8
 * replaced the last two placeholders (Stats and Settings). Kept as the shape a future route
 * starts from.
 */
@Suppress("unused")
@Composable
private fun Placeholder(
    title: String,
    detail: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = DexTheme.colors.fg,
        )
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = DexTheme.colors.faint,
            )
        }
    }
}
