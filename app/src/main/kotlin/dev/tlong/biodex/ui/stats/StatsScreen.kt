package dev.tlong.biodex.ui.stats

import dev.tlong.biodex.ui.common.framedModel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.photo.ownedFileModel
import dev.tlong.biodex.ui.common.DexBackButton
import androidx.compose.foundation.layout.statusBarsPadding
import dev.tlong.biodex.ui.common.ClassMeter
import dev.tlong.biodex.ui.common.EcosystemMeter
import dev.tlong.biodex.ui.common.EcosystemMeterPair
import dev.tlong.biodex.ui.common.MeterGroupHeader
import dev.tlong.biodex.ui.common.MeterBar
import dev.tlong.biodex.ui.common.ProgressPill
import dev.tlong.biodex.ui.common.RegionPill
import dev.tlong.biodex.ui.common.SectionHeader
import dev.tlong.biodex.ui.common.RatingStars
import dev.tlong.biodex.ui.common.Silhouettes
import dev.tlong.biodex.ui.common.SilhouetteIcon
import dev.tlong.biodex.ui.common.Sparkle
import dev.tlong.biodex.ui.theme.DexTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Frame 5 of `mockup.html` (M15/S08): the big fraction with its meter, the seven ecosystem
 * meters, the class bars, and the recently-caught strip.
 *
 * Everything on this screen is read-only and derived — nothing here can change the
 * collection, which is why it is the screen the user can trust to reconcile with the grid.
 */
@Composable
fun StatsRoute(
    onBack: () -> Unit,
    onOpenSpecies: (String) -> Unit,
) {
    val container = LocalContext.current.appContainer
    val viewModel: StatsViewModel = viewModel(factory = StatsViewModel.factory(container))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatsScreen(state = state, onBack = onBack, onOpenSpecies = onOpenSpecies)
}

@Composable
fun StatsScreen(
    state: StatsUiState,
    onBack: () -> Unit,
    onOpenSpecies: (String) -> Unit,
) {
    val colors = DexTheme.colors
    Scaffold(
        containerColor = colors.bg,
        topBar = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(end = 12.dp),
            ) {
                DexBackButton(onBack = onBack)
                Text(
                    text = "Stats",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = colors.fg,
                )
                Box(modifier = Modifier.weight(1f))
                if (state.regionLabel.isNotEmpty()) RegionPill(state.regionLabel)
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                ProgressPill(caught = state.overall.caught, total = state.overall.total)
                if (state.showNonAnimals) {
                    ProgressPill(
                        caught = state.nonAnimals.caught,
                        total = state.nonAnimals.total,
                        color = colors.warn,
                        glyph = "🌿",
                    )
                }
            }

            OverallMeter(state)
            if (state.shinySightings > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    Sparkle(description = null)
                    val unit = if (state.shinySightings == 1) "sighting" else "sightings"
                    Text("Shiny · ${state.shinySpecies} species · ${state.shinySightings} $unit", color = colors.fg)
                }
            }
            PhotographyCard(state.photography)

            SectionHeader(ecosystemHeader(state))
            if (state.ecosystems.isEmpty()) {
                EmptyNote("No ecosystems yet.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.ecosystems.forEach { progress ->
                        if (state.showNonAnimals) {
                            EcosystemMeterPair(
                                label = progress.ecosystem.name,
                                animals = progress.animals,
                                nonAnimals = progress.nonAnimals,
                            )
                        } else {
                            EcosystemMeter(
                                label = progress.ecosystem.name,
                                meter = progress.animals,
                            )
                        }
                    }
                }
            }

            SectionHeader("By class")
            if (state.classes.isEmpty()) {
                EmptyNote("No species yet.")
            } else if (!state.showNonAnimals) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.classes.forEach { row ->
                        ClassMeter(label = row.label, meter = row.meter)
                    }
                }
            } else {
                // 11.4's groups. A group whose list is empty draws no sub-header, so a region
                // with only one collection in it never shows a heading over nothing.
                ClassGroup("Animals", state.animalClasses, colors.accent)
                ClassGroup("Non-animals", state.nonAnimalClasses, colors.warn)
            }

            SectionHeader("Recently caught")
            if (state.recent.isEmpty()) {
                EmptyNote("Nothing caught yet — register your first species from the dex.")
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                ) {
                    state.recent.forEach { catch ->
                        RecentCatchTile(catch, onClick = { onOpenSpecies(catch.speciesId) })
                    }
                }
            }

            Box(modifier = Modifier.height(16.dp))
            if (state.missingSketches.isNotEmpty()) {
                var expanded by remember(state.regionLabel) { mutableStateOf(false) }
                TextButton(onClick = { expanded = !expanded }) {
                    val arrow = if (expanded) "▴" else "▾"
                    Text("Missing sketches · ${state.missingSketches.size}  $arrow", color = colors.muted)
                }
                if (expanded) {
                    SelectionContainer {
                        Text(
                            state.missingSketches.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.fg,
                        )
                    }
                }
            }
        }
    }
}

/** D134 keeps the two collection fractions side by side. */
@Composable
private fun OverallMeter(state: StatsUiState) {
    val colors = DexTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .border(1.dp, colors.rule, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (state.showNonAnimals) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CollectionBlock("Animals", state.overall, colors.accent, Modifier.weight(1f))
                CollectionBlock("Non-animals", state.nonAnimals, colors.warn, Modifier.weight(1f))
            }
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${state.overall.caught}",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = colors.fg,
                )
                Text(
                    text = " / ${state.overall.total}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = colors.muted,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
        summaryLine(state).takeIf { it.isNotEmpty() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
        if (!state.showNonAnimals) {
            MeterBar(
                fraction = state.overall.fraction,
                fill = colors.accent,
                height = 10,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CollectionBlock(
    label: String,
    meter: dev.tlong.biodex.domain.Meter,
    fill: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val colors = DexTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            ),
            color = colors.muted,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${meter.caught}",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = colors.fg,
                maxLines = 1,
            )
            Text(
                text = " / ${meter.total}",
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = colors.muted,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        MeterBar(fraction = meter.fraction, fill = fill, height = 8, modifier = Modifier.fillMaxWidth())
    }
}

/** One group of class bars under its sub-header; nothing at all when the group is empty. */
@Composable
private fun ClassGroup(
    label: String,
    rows: List<ClassRow>,
    fill: androidx.compose.ui.graphics.Color,
) {
    if (rows.isEmpty()) return
    MeterGroupHeader(label)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row -> ClassMeter(label = row.label, meter = row.meter, fill = fill) }
    }
}

/**
 * The section header over the ecosystem meters, naming the collections whose bars are stacked
 * in each row so the `12/24 · 1/9` cell can be read without counting bars.
 */
internal fun ecosystemHeader(state: StatsUiState): String =
    if (state.showNonAnimals) "By ecosystem · animals / non-animals" else "By ecosystem"

/**
 * The mockup's `39% caught · 3 of your own · last new catch Aug 30, 2026`. Each clause
 * disappears when it has nothing to say, rather than reading "0".
 *
 * D29 dropped the `+`: the user's own species are inside the fractions now, so the clause
 * says how many of the caught species they added rather than announcing an extra pile.
 *
 * The percentage is dropped once the region has a second collection: frame 5 drops it too, and
 * one percentage over two or three life lists would have to blend them, which D13 forbids.
 * Each collection's own bar carries its share instead.
 */
internal fun summaryLine(state: StatsUiState): String = buildList {
    if (!state.showNonAnimals) add("${state.percentCaught}% caught")
    if (state.userAdded > 0) add("${state.userAdded} of your own")
    state.lastCatchAt?.let { add("last new catch ${statsDateFormat.format(Date(it))}") }
}.joinToString(" · ")

/** `.recent .ph` — one tile: the species' own photo if it has one, else its silhouette. */
@Composable
private fun RecentCatchTile(catch: RecentCatch, onClick: () -> Unit) {
    val colors = DexTheme.colors
    val context = LocalContext.current
    val thumbModel = remember(catch.thumbPath) { ownedFileModel(context.filesDir, catch.thumbPath) }
    Column(
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.card)
            .border(1.dp, colors.rule, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(colors.silBg),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbModel != null) {
                AsyncImage(
                    model = framedModel(thumbModel, catch.framing),
                    contentDescription = null,
                    contentScale = if (catch.framing == null) ContentScale.Crop else ContentScale.Fit,
                    error = painterResource(
                        Silhouettes.resolve(context, catch.silhouetteRes, catch.taxClass),
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                SilhouetteIcon(
                    silhouetteRes = catch.silhouetteRes,
                    taxClass = catch.taxClass,
                    size = 44.dp,
                    tint = colors.accent,
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            Text(
                text = catch.commonName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = recentDateFormat.format(Date(catch.caughtAt)),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = colors.faint,
            )
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = DexTheme.colors.faint,
        modifier = Modifier.padding(vertical = 6.dp),
    )
}

private val statsDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
private val recentDateFormat = SimpleDateFormat("MMM dd", Locale.getDefault())

@Composable
private fun PhotographyCard(stats: PhotographyStats) {
    val peak = stats.counts.maxOrNull() ?: return
    if (peak == 0) return
    val colors = DexTheme.colors
    SectionHeader("Photography")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "${stats.threeStarSpecies} three-star species · ${stats.improvedSpecies} improved",
            style = MaterialTheme.typography.titleSmall,
            color = colors.fg,
        )
        Text(
            "Improved species beat a previous best. Only linked photos count.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
        )
        for (score in 6 downTo 1) {
            val count = stats.counts[score - 1]
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RatingStars(score)
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(colors.rule)) {
                    Box(Modifier.fillMaxWidth(count.toFloat() / peak).height(6.dp).background(colors.accent))
                }
                Text(count.toString(), Modifier.width(42.dp), color = colors.fg,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
