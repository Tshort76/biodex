package dev.tlong.biodex.ui.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.repo.ALL_REGIONS_ID
import dev.tlong.biodex.data.usage.Action
import dev.tlong.biodex.domain.Region
import dev.tlong.biodex.ui.common.PrimaryCta
import dev.tlong.biodex.ui.common.SpeciesCell
import dev.tlong.biodex.ui.theme.DexTheme
import kotlinx.coroutines.delay

@Composable
fun DexGridRoute(
    onOpenSpecies: (speciesId: String, visibleSpeciesIds: List<String>) -> Unit,
    /** D78: the ＋ picks a photo; Identify names it and captures it. */
    onAddPhoto: () -> Unit,
    /** D69: looks the name up and opens the add screen with it. */
    onAddSpecies: (name: String) -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    /** D77: a species just captured on its entry — scrolled to the top once, then cleared. */
    scrollToSpeciesId: String? = null,
    /** D77: a brief note to show on arrival, such as "+1 photo". */
    note: String? = null,
    onArrivalHandled: () -> Unit = {},
) {
    val container = LocalContext.current.appContainer
    val viewModel: DexGridViewModel = viewModel(factory = DexGridViewModel.factory(container))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val regions by viewModel.regions.collectAsStateWithLifecycle()
    val showcase by viewModel.showcase.collectAsStateWithLifecycle()
    val activeRegion by viewModel.activeRegion.collectAsStateWithLifecycle()
    // A cached grid may still show the old catch status until Room emits.
    val target = scrollToSpeciesId?.let { id -> state.unfiltered.find { it.id == id && it.caught } }
    var prepared by remember(scrollToSpeciesId) { mutableStateOf<DexGridFilters?>(null) }
    LaunchedEffect(target?.id) {
        if (target != null) {
            prepared = viewModel.revealCapture(target.taxClass, target.shinyCount > 0)
        }
    }
    LaunchedEffect(scrollToSpeciesId) {
        if (scrollToSpeciesId != null) {
            // A restored target may no longer belong to this region.
            delay(5_000)
            onArrivalHandled()
        }
    }

    DexGridScreen(
        state = state,
        onClearFilters = viewModel::clearFilters,
        onQueryChange = {
            if (state.query.isBlank() && it.isNotBlank()) container.usage.record(Action.SEARCH)
            viewModel.onQueryChange(it)
        },
        onFilters = {
            if (it.caught != state.filters.caught) container.usage.record(Action.STATUS_FILTER)
            if (it.taxClass != state.filters.taxClass) container.usage.record(Action.CLASS_FILTER)
            viewModel.onFilters(it)
        },
        onSort = {
            container.usage.record(Action.SORT)
            viewModel.onSort(it)
        },
        onOpenSpecies = { speciesId -> onOpenSpecies(speciesId, state.species.map { it.id }) },
        onAddPhoto = onAddPhoto,
        onAddSpecies = onAddSpecies,
        onOpenStats = onOpenStats,
        onOpenSettings = onOpenSettings,
        scrollToSpeciesId = scrollToSpeciesId.takeIf { prepared == state.filters },
        note = note,
        onArrivalHandled = onArrivalHandled,
        regions = regions,
        activeRegionId = activeRegion,
        showcase = showcase,
        onShowcase = viewModel::onShowcase,
        onRegion = {
            container.usage.record(Action.REGION)
            viewModel.onRegion(it)
        },
    )
}

@Composable
fun DexGridScreen(
    state: DexGridUiState,
    onQueryChange: (String) -> Unit,
    onFilters: (DexGridFilters) -> Unit,
    onSort: (DexSort) -> Unit,
    onOpenSpecies: (String) -> Unit,
    onAddPhoto: () -> Unit,
    onAddSpecies: (name: String) -> Unit = {},
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    scrollToSpeciesId: String? = null,
    note: String? = null,
    onArrivalHandled: () -> Unit = {},
    regions: List<Region> = emptyList(),
    activeRegionId: String = ALL_REGIONS_ID,
    showcase: Boolean = true,
    onShowcase: (Boolean) -> Unit = {},
    onRegion: (String) -> Unit = {},
    onClearFilters: () -> Unit = {},
) {
    val colors = DexTheme.colors
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val gridState = rememberLazyGridState()
    val spans = remember(showcase, state.species) {
        if (showcase) showcaseSpans(state.species) else null
    }
    // Save the inputs alongside the scroll position so Back preserves both.
    val inputs = listOf(activeRegionId, state.sort.name, state.query, state.filters.caught.name,
        state.filters.collection.name, state.filters.taxClass?.name.orEmpty(), state.filters.shinyOnly.toString())
    var shownInputs by rememberSaveable { mutableStateOf(ArrayList(inputs)) }
    var highlighted by remember { mutableStateOf<String?>(null) }
    var shownNote by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(inputs, scrollToSpeciesId, state.species) {
        if (state.loading) return@LaunchedEffect
        if (scrollToSpeciesId != null) {
            if (state.query.isNotEmpty()) return@LaunchedEffect
            val index = state.species.indexOfFirst { it.id == scrollToSpeciesId && it.caught }
            if (index < 0) return@LaunchedEffect
            gridState.scrollToItem(index)
            highlighted = scrollToSpeciesId
            shownNote = note
            shownInputs = ArrayList(inputs)
            onArrivalHandled()
        } else if (inputs != shownInputs) {
            if (state.species.isNotEmpty()) gridState.scrollToItem(0)
            shownInputs = ArrayList(inputs)
        }
    }
    LaunchedEffect(highlighted) {
        if (highlighted != null) {
            delay(1_800)
            highlighted = null
            shownNote = null
        }
    }
    Box {
        Scaffold(
            containerColor = colors.bg,
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(horizontal = 4.dp),
            ) {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    GridToolbar(
                        state, onQueryChange, onFilters, onSort, showcase,
                        onShowcase = {
                            if (it != showcase) {
                                gridState.requestScrollToItem(gridState.firstVisibleItemIndex)
                                onShowcase(it)
                            }
                        },
                        regions, activeRegionId, onRegion, onOpenStats, onAddPhoto, onOpenSettings,
                    )
                    // D78, D81: a search the dex does not hold is where a species is added by name —
                    // offered even when near-misses are listed, since none of them is the one typed.
                    if (!state.loading && state.addableName != null) {
                        AddToDexButton(name = state.addableName, onClick = { onAddSpecies(state.addableName) })
                    }
                }
                when {
                    state.loading -> CentredNote("Loading the catalogue…")
                    state.species.isEmpty() && (state.isFiltered || activeRegionId != ALL_REGIONS_ID) -> Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (state.addableName == null) Text("No species match.", color = colors.muted)
                        TextButton(onClick = onClearFilters) { Text("Clear filters", color = colors.accent) }
                    }
                    state.species.isEmpty() -> CentredNote("The catalogue is empty.")
                    else -> LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(if (showcase || landscape) 6 else 3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = if (showcase) 8.dp else 0.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (showcase) 10.dp else 4.dp),
                        verticalArrangement = Arrangement.spacedBy(if (showcase) 16.dp else 4.dp),
                    ) {
                        itemsIndexed(
                            state.species,
                            key = { _, species -> species.id },
                            span = { index, _ -> GridItemSpan(spans?.get(index) ?: 1) },
                        ) { index, species ->
                            val modifier = if (species.id == highlighted) {
                                Modifier.border(3.dp, colors.accent, RoundedCornerShape(10.dp))
                            } else Modifier
                            val open = { onOpenSpecies(species.id) }
                            if (spans == null) SpeciesCell(species, open, modifier)
                            else ShowcaseCell(species, spans[index] == 6, modifier, open)
                        }
                    }
                }
            }
        }
        shownNote?.let { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.accent,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.accentSoft)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun AddToDexButton(name: String, onClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(bottom = 10.dp),
    ) {
        Text(
            text = "“$name” isn’t in your dex.",
            style = MaterialTheme.typography.bodySmall,
            color = DexTheme.colors.muted,
        )
        PrimaryCta(label = "＋ Add to Dex", enabled = true, onClick = onClick)
    }
}

@Composable
private fun CentredNote(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = DexTheme.colors.faint,
        )
    }
}
