package dev.tlong.biodex.ui.grid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.data.repo.ALL_REGIONS_ID
import dev.tlong.biodex.domain.Region
import dev.tlong.biodex.ui.common.Sparkle
import dev.tlong.biodex.ui.theme.DexTheme

private enum class GridSheet { FILTERS, SORT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GridToolbar(
    state: DexGridUiState,
    onQueryChange: (String) -> Unit,
    onFilters: (DexGridFilters) -> Unit,
    onSort: (DexSort) -> Unit,
    showcase: Boolean,
    onShowcase: (Boolean) -> Unit,
    regions: List<Region>,
    activeRegionId: String,
    onRegion: (String) -> Unit,
    onOpenStats: () -> Unit,
    onAddPhoto: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = DexTheme.colors
    val filters = state.filters
    var sheet by remember { mutableStateOf<GridSheet?>(null) }
    val regional = activeRegionId != ALL_REGIONS_ID
    val filtered = regional || !filters.isEmpty
    GridAppBar(
        state, filtered, onQueryChange,
        openFilters = { sheet = GridSheet.FILTERS },
        openSort = { sheet = GridSheet.SORT },
        onOpenStats, onAddPhoto, onOpenSettings,
    )
    if (filtered) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (regional) {
                val name = regions.find { it.id == activeRegionId }?.name ?: state.regionLabel
                ActiveFilter(name) { onRegion(ALL_REGIONS_ID) }
            }
            if (filters.caught != CaughtFilter.ALL) {
                ActiveFilter(filters.caught.label) { onFilters(filters.copy(caught = CaughtFilter.ALL)) }
            }
            if (filters.shinyOnly) {
                ActiveFilter("Shiny") { onFilters(filters.copy(shinyOnly = false)) }
            }
            if (filters.collection != CollectionFilter.ALL) {
                ActiveFilter(filters.collection.label) { onFilters(filters.withCollection(CollectionFilter.ALL)) }
            }
            filters.taxClass?.let { taxClass ->
                ActiveFilter(taxClass.chipLabel()) { onFilters(filters.copy(taxClass = null)) }
            }
        }
    }
    val current = sheet ?: return
    ModalBottomSheet(
        onDismissRequest = { sheet = null },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.card,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            when (current) {
                GridSheet.SORT -> {
                    Text("View & Sort", style = MaterialTheme.typography.headlineSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!showcase, { onShowcase(false) }, { Text("Compact") })
                        FilterChip(showcase, { onShowcase(true) }, { Text("Showcase") })
                    }
                    Text("Sort by", style = MaterialTheme.typography.titleMedium)
                    DexSort.entries.forEach { order ->
                        val active = order == state.sort
                        TextButton(
                            modifier = Modifier.fillMaxWidth().semantics { selected = active },
                            onClick = {
                                onSort(order)
                                sheet = null
                            },
                        ) {
                            Text(order.label(), modifier = Modifier.weight(1f), color = if (active) colors.accent else colors.fg)
                            if (active) Text("✓", color = colors.accent)
                        }
                    }
                }
                GridSheet.FILTERS -> {
                    var draft by remember(filters) { mutableStateOf(filters) }
                    var region by remember(activeRegionId) { mutableStateOf(activeRegionId) }
                    Text("Region", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(region == ALL_REGIONS_ID, { region = ALL_REGIONS_ID }, { Text("All") })
                        regions.filter { it.id != ALL_REGIONS_ID }.forEach { item ->
                            FilterChip(region == item.id, { region = item.id }, { Text(item.name) })
                        }
                    }
                    Text("Catch status", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CaughtFilter.entries.forEach { status ->
                            FilterChip(
                                selected = draft.caught == status,
                                onClick = {
                                    draft = draft.copy(
                                        caught = status,
                                        shinyOnly = draft.shinyOnly && status != CaughtFilter.UNCAUGHT,
                                    )
                                },
                                label = { Text(status.label) },
                            )
                        }
                    }
                    FilterChip(
                        selected = draft.shinyOnly,
                        onClick = {
                            draft = draft.copy(
                                shinyOnly = !draft.shinyOnly,
                                caught = if (draft.caught == CaughtFilter.UNCAUGHT) CaughtFilter.ALL else draft.caught,
                            )
                        },
                        leadingIcon = { Sparkle(description = null, filled = draft.shinyOnly) },
                        label = { Text("Shiny") },
                    )
                    Text("Collection", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CollectionFilter.entries.forEach { value ->
                            FilterChip(
                                selected = draft.collection == value,
                                onClick = { draft = draft.withCollection(value) },
                                label = { Text(value.label) },
                            )
                        }
                    }
                    Text("Class", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = draft.taxClass == null,
                            onClick = { draft = draft.copy(taxClass = null) },
                            label = { Text("All classes") },
                        )
                        val classes = regions.find { it.id == region }?.classes ?: state.availableClasses
                        classChips(draft, classes).forEach { taxClass ->
                            FilterChip(
                                selected = draft.taxClass == taxClass,
                                onClick = { draft = draft.copy(taxClass = taxClass) },
                                label = { Text(taxClass.chipLabel()) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(onClick = {
                            draft = DexGridFilters()
                            region = ALL_REGIONS_ID
                        }) { Text("Clear") }
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (region != activeRegionId) onRegion(region)
                                onFilters(draft)
                                sheet = null
                            },
                        ) { Text("Show results") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveFilter(label: String, onRemove: () -> Unit) {
    FilterChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = { Text("×", Modifier.semantics { contentDescription = "Remove filter" }) },
    )
}
