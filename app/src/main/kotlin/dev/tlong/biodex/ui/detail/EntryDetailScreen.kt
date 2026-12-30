package dev.tlong.biodex.ui.detail

import dev.tlong.biodex.domain.CoverChoice
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.ui.common.DexBackBar
import dev.tlong.biodex.ui.common.RangeMap
import dev.tlong.biodex.ui.common.ScientificName
import dev.tlong.biodex.ui.common.UsesSection
import dev.tlong.biodex.ui.common.label
import dev.tlong.biodex.ui.common.symbol
import dev.tlong.biodex.ui.theme.DexTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EntryDetailScreen(
    state: EntryDetailUiState,
    filesDir: String,
    onBack: () -> Unit,
    onCapture: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onOpenNearest: () -> Unit,
    onChooseCover: (CoverChoice) -> Unit = {},
    onTrackSex: (Boolean) -> Unit = {},
) {
    val colors = DexTheme.colors
    Scaffold(containerColor = colors.bg) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 12.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                DexBackBar(onBack = onBack)
                state.detail?.summary?.let {
                    Text(it.displayNumber, color = colors.muted, style = MaterialTheme.typography.labelMedium)
                }
            }
            Column(modifier = Modifier.padding(horizontal = 2.dp).padding(bottom = 16.dp)) {
                val detail = state.detail
                when {
                    state.loading -> Text(
                        text = "Loading…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.faint,
                    )

                    detail == null -> Text(
                        text = "That species is not in the catalogue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.faint,
                    )

                    else -> DetailBody(
                        detail = detail,
                        state = state,
                        filesDir = filesDir,
                        onCapture = onCapture,
                        onOpenPhoto = onOpenPhoto,
                        onOpenNearest = onOpenNearest,
                        onChooseCover = onChooseCover,
                        onTrackSex = onTrackSex,
                        onMerged = onBack,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailBody(
    detail: SpeciesDetail,
    state: EntryDetailUiState,
    filesDir: String,
    onCapture: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onOpenNearest: () -> Unit,
    onChooseCover: (CoverChoice) -> Unit,
    onTrackSex: (Boolean) -> Unit,
    onMerged: () -> Unit,
) {
    val colors = DexTheme.colors
    val summary = detail.summary
    val ecosystemNames = state.ecosystemNames
    val captures = state.captures

    val rows = sightingRows(captures)
    SpeciesHero(detail, rows, filesDir, onChooseCover, onTrackSex, onMerged)

    // Frame 7's `.sci` reads "Amanita muscaria · mushroom": a fungus's growth form is not
    // guessable from its silhouette the way a bird's class is, so the fungal detail names it.
    summary.scientificName?.let { name ->
        ScientificName(
            if (summary.kingdom == Kingdom.FUNGUS) "$name · ${summary.taxClass.wireName}" else name,
        )
    }

    HorizontalDivider(color = colors.rule)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (captures.isEmpty()) "Sightings" else "Sightings (${captures.size})",
                style = MaterialTheme.typography.titleMedium,
                color = colors.fg,
            )
            if (captures.isNotEmpty()) {
                if (summary.taxClass == TaxClass.INSECT) {
                    InsectStage.entries.forEach { stage ->
                        ProgressLabel(stage.label, stage in summary.recordedInsectStages)
                    }
                }
                if (summary.tracksSex) {
                    SightingSex.progressOptions.forEach { sex ->
                        ProgressLabel("${sex.symbol} ${sex.label}", sex in summary.recordedSexes)
                    }
                }
            }
        }
        IconButton(onClick = onCapture, modifier = Modifier.size(48.dp)) {
            Box(
                modifier = Modifier.size(32.dp).background(colors.accentSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "＋",
                    color = colors.accent,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = "Add sighting" },
                )
            }
        }
    }
    if (captures.isEmpty()) {
        HorizontalDivider(color = colors.rule)
    } else {
        SightingsList(
            speciesId = summary.id,
            rows = rows,
            filesDir = filesDir,
            onOpen = onOpenPhoto,
        )
    }

    // M20. Reached only when the lookup could not run — online, the ViewModel has already
    // sent the user to the confirmation card by the time this frame is composed.
    if (summary.detailsPending) {
        Text(
            text = if (state.online) {
                "Details pending — the lookup found nothing for this name yet. It will try " +
                    "again the next time you open this entry."
            } else {
                "Details pending — connect to the internet and open this entry to fill in " +
                    "its name, habitat and reference link."
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.warn,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.warnSoft)
                .padding(10.dp),
        )
    }

    state.rangeMap?.let { map ->
        GuideSection("Range map", !summary.caught) {
            RangeMap(grid = map.grid, cells = map.cells)
        }
    }
    GuideSection("Habitat", !summary.caught) {
        if (ecosystemNames.isNotEmpty()) {
            Text(
                ecosystemNames.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = colors.warn,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Text(
            detail.habitatText ?: detail.description ?: "No habitat text bundled.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.fg,
        )
    }
    summary.sexingHint?.let { hint ->
        GuideSection("Sex identification", !summary.caught) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = colors.fg)
        }
    }
    state.uses?.let { UsesSection(content = it, modifier = Modifier.padding(top = 2.dp)) }
    if (summary.lineage.isKnown) NearestLink(onClick = onOpenNearest)
}

@Composable
private fun ProgressLabel(label: String, recorded: Boolean) {
    val colors = DexTheme.colors
    Text(
        "$label ${if (recorded) "✓" else "○"}",
        color = if (recorded) colors.ok else colors.muted,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(start = 10.dp).semantics {
            stateDescription = if (recorded) "Recorded" else "Still to find"
        },
    )
}

@Composable
private fun GuideSection(title: String, initiallyOpen: Boolean, content: @Composable () -> Unit) {
    val colors = DexTheme.colors
    var open by rememberSaveable(initiallyOpen) { mutableStateOf(initiallyOpen) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { open = !open }
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
            .heightIn(min = 48.dp),
    ) {
        Text(title, Modifier.weight(1f), color = colors.fg, style = MaterialTheme.typography.titleSmall)
        Text(if (open) "⌃" else "⌄", color = colors.accent)
    }
    if (open) Column(Modifier.padding(bottom = 12.dp)) { content() }
    HorizontalDivider(color = colors.rule)
}

private val caughtDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

internal fun formatCaughtDate(caughtAt: Long?): String =
    caughtAt?.let { caughtDateFormat.format(Date(it)) } ?: ""
