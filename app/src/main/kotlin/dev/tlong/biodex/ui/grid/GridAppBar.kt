package dev.tlong.biodex.ui.grid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.R
import dev.tlong.biodex.ui.common.DexBackButton
import dev.tlong.biodex.ui.theme.DexTheme

@Composable
internal fun GridAppBar(
    state: DexGridUiState,
    filtered: Boolean,
    onQueryChange: (String) -> Unit,
    openFilters: () -> Unit,
    openSort: () -> Unit,
    onOpenStats: () -> Unit,
    onAddPhoto: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = DexTheme.colors
    var editing by remember { mutableStateOf(false) }
    BackHandler(enabled = editing) { editing = false }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (editing) DexBackButton(onBack = { editing = false })
        val search = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(colors.codeBg)
        if (editing) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            BasicTextField(
                value = state.query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.fg),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { editing = false }),
                modifier = search.focusRequester(focus).semantics { contentDescription = "Search species" }
                    .padding(12.dp),
                decorationBox = { field ->
                    Box {
                        if (state.query.isEmpty()) Text("Search species…", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                        field()
                    }
                },
            )
            IconButton(onClick = { onQueryChange("") }) {
                Icon(painterResource(R.drawable.ic_close), "Clear search", tint = colors.muted)
            }
        } else {
            Row(
                search.clickable(onClickLabel = "Search species") { editing = true }
                    .heightIn(min = 48.dp).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_search_species), "Search species", Modifier.size(18.dp), tint = colors.muted)
                Text(
                    state.query.ifEmpty { "Search…" }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.query.isEmpty()) colors.muted else colors.fg,
                )
            }
            IconButton(onClick = openFilters) {
                Icon(painterResource(R.drawable.ic_grid_filters), "Filters", tint = if (filtered) colors.accent else colors.muted)
            }
            IconButton(onClick = openSort) {
                Icon(
                    painterResource(R.drawable.ic_grid_sort), "View and sort by ${state.sort.label()}",
                    tint = if (state.sort == DexSort.DEFAULT) colors.muted else colors.accent,
                )
            }
            IconButton(onClick = onOpenStats) {
                Icon(
                    painterResource(R.drawable.ic_grid_stats),
                    contentDescription = "Stats",
                    tint = colors.muted,
                )
            }
            IconButton(onClick = onAddPhoto) {
                Icon(
                    painterResource(R.drawable.ic_grid_add),
                    contentDescription = "Add photo",
                    tint = colors.accent,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    painterResource(R.drawable.ic_grid_settings),
                    contentDescription = "Settings",
                    tint = colors.muted,
                )
            }
        }
    }
}
