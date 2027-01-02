package dev.tlong.biodex.ui.grid

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.ui.common.InsectStageBadges
import dev.tlong.biodex.ui.common.NO_OWN_PHOTO_MARK
import dev.tlong.biodex.ui.common.RatingStars
import dev.tlong.biodex.ui.common.SightingSexBadges
import dev.tlong.biodex.ui.common.Sparkle
import dev.tlong.biodex.ui.common.SpeciesCover
import dev.tlong.biodex.ui.common.tileGlyph
import dev.tlong.biodex.ui.common.tileStateFor
import dev.tlong.biodex.ui.theme.DexTheme

private fun SpeciesSummary.priority(): Int = when {
    coverAspect == null -> 0
    coverShiny -> 4
    coverRatingHalfStars == 6 -> 3
    coverAspect > 1.1f -> 2
    else -> 1
}

/** Six slots per row. A trio can align a featured photo without changing reading order. */
internal fun showcaseSpans(rows: List<SpeciesSummary>): IntArray {
    val spans = IntArray(rows.size)
    var i = 0
    var lastFeature = -5
    while (i < rows.size) {
        val remaining = rows.size - i
        val priority = rows[i].priority()
        val next = rows.getOrNull(i + 2)?.priority() ?: 0
        val count = when {
            remaining == 1 -> 1
            priority > 0 && i - lastFeature >= (if (priority >= 3) 3 else 5) &&
                priority >= maxOf(rows[i + 1].priority(), next) -> 1
            priority == 0 && remaining >= 5 && i - lastFeature >= 5 &&
                (1..4).all { rows[i + it].priority() == 0 } -> 1
            remaining == 3 && next == 0 -> 3
            remaining >= 4 && rows[i + 3].priority() > next -> 3
            else -> 2
        }
        if (count == 1) lastFeature = i
        spans.fill(6 / count, i, i + count)
        i += count
    }
    return spans
}

@Composable
internal fun ShowcaseCell(species: SpeciesSummary, wide: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = DexTheme.colors
    Column(
        modifier.semantics { stateDescription = if (species.caught) "Caught" else "Uncaught" }
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val ratio = if (wide) (species.coverAspect ?: 1.5f).coerceIn(1f, 2.2f) else 1f
        SpeciesCover(
            species, grid = false,
            modifier = Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(12.dp)),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                species.commonName,
                modifier = Modifier.weight(1f),
                style = if (wide) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleSmall,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                color = if (species.caught) colors.fg else colors.muted,
            )
            if (wide) species.bestRatingHalfStars?.let { RatingStars(it) }
        }
        if (species.caught) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (!wide) species.bestRatingHalfStars?.let { RatingStars(it) }
                if (species.shinyCount > 0) Sparkle()
                InsectStageBadges(species.recordedInsectStages)
                if (species.tracksSex) SightingSexBadges(species.recordedSexes)
                tileGlyph(tileStateFor(species))?.let {
                    Text("$it $NO_OWN_PHOTO_MARK", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                }
            }
        }
    }
}
