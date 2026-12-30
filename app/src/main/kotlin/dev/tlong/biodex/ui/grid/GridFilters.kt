package dev.tlong.biodex.ui.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import dev.tlong.biodex.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.ui.common.Sparkle
import dev.tlong.biodex.ui.theme.DexTheme

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.codeBg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_search_species), null, Modifier.size(18.dp), tint = colors.muted)
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search species…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = colors.fg,
                    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Text(
                text = "✕",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Clear search") { onQueryChange("") }
                    .padding(horizontal = 4.dp),
            )
        }
    }
}


private enum class GridSheet { FILTERS, SORT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GridToolbar(
    state: DexGridUiState,
    onQueryChange: (String) -> Unit,
    onFilters: (DexGridFilters) -> Unit,
    onSort: (DexSort) -> Unit,
) {
    val colors = DexTheme.colors
    val filters = state.filters
    var sheet by remember { mutableStateOf<GridSheet?>(null) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(bottom = if (filters.isEmpty) 8.dp else 0.dp),
    ) {
        Box(Modifier.weight(1f)) { SearchField(state.query, onQueryChange) }
        IconButton(onClick = { sheet = GridSheet.FILTERS }) {
            Icon(
                painterResource(R.drawable.ic_grid_filters),
                contentDescription = "Filters",
                tint = if (filters.isEmpty) colors.muted else colors.accent,
            )
        }
        IconButton(onClick = { sheet = GridSheet.SORT }) {
            Icon(
                painterResource(R.drawable.ic_grid_sort),
                contentDescription = "Sort by ${state.sort.label()}",
                tint = if (state.sort == DexSort.DEFAULT) colors.muted else colors.accent,
            )
        }
    }
    if (!filters.isEmpty) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        classChips(draft, state.availableClasses).forEach { taxClass ->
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
                        TextButton(onClick = { draft = DexGridFilters() }) { Text("Clear") }
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = {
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
