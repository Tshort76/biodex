package dev.tlong.biodex.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.ui.theme.DexTheme

// ---------------------------------------------------------------------------
// The component vocabulary of ARCHITECTURE.md 6.4, each element matching one
// piece of mockup.html's CSS. Nothing here reaches a repository or a ViewModel:
// every component takes plain values, which is what makes the previews cheap.
// ---------------------------------------------------------------------------

/** `.appbar .region` — the region name as an uppercase warn-on-warnSoft pill. */
@Composable
fun RegionPill(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.sp),
        color = DexTheme.colors.warn,
        modifier = modifier
            .clip(CircleShape)
            .background(DexTheme.colors.warnSoft)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/**
 * `.appbar .prog` — `47/120` on accentSoft, tabular so it does not jitter.
 *
 * Two of these sit side by side once a region has fungi (M29), which is why the colour is a
 * parameter and the slash has no spaces around it: the animal pill is accent, the plant pill
 * is `ok` with a leaf, and the pair has to fit beside the title on a phone.
 */
@Composable
fun ProgressPill(
    caught: Int,
    total: Int,
    modifier: Modifier = Modifier,
    color: Color = DexTheme.colors.accent,
    glyph: String? = null,
) {
    Text(
        text = if (glyph == null) "$caught/$total" else "$glyph $caught/$total",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        maxLines = 1,
        color = color,
        modifier = modifier
            .clip(CircleShape)
            .background(DexTheme.colors.accentSoft)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** `.chip` / `.chip.on` — outlined when off, accent on accentSoft when selected. */
@Composable
fun DexFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DexTheme.colors
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = if (selected) colors.accent else colors.muted,
        maxLines = 1,
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) colors.accentSoft else Color.Transparent)
            .border(1.dp, if (selected) colors.accent else colors.rule, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** `.sechd` — the small uppercase faint section header used all over the detail screen. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        ),
        color = DexTheme.colors.faint,
        modifier = modifier.padding(top = 10.dp, bottom = 2.dp),
    )
}

/** `.attr` — the fine print under the detail screen. */
@Composable
fun AttributionLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
        color = DexTheme.colors.faint,
        modifier = modifier,
    )
}

/** D131. Overlay the name and badges on the full frame. */
@Composable
fun SpeciesCell(
    species: SpeciesSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DexTheme.colors
    val tileState = tileStateFor(species)
    val accented = tileWearsAccentChrome(tileState)
    SpeciesCover(
        species = species,
        grid = true,
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (accented) colors.accentSoft else colors.card)
            .border(
                1.dp,
                if (accented) colors.accent else colors.rule,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick),
    ) { source ->
        val lightPaper = source is TileImage.Sketch && colors.sketchShade.alpha == 0f
        val ground = if (lightPaper) GuidePaper else Color.Black.copy(alpha = 0.84f)
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.55f to ground, 1f to ground))
                .padding(start = 5.dp, end = 5.dp, top = 14.dp, bottom = 4.dp),
        ) {
            tileGlyph(tileState)?.let { glyph ->
                Text(
                    text = "$glyph $NO_OWN_PHOTO_MARK",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (lightPaper) Color(0xFF166454) else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = species.commonName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 13.sp,
                ),
                color = when {
                    lightPaper -> if (species.caught) Color(0xFF28251D) else Color(0xFF655D4F)
                    else -> Color.White
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val imageFailed = source == null
        if (species.caught) {
            // M44. Filled and green when the cell is showing a shape, quiet when it is
            // showing a picture: the tick has to carry "caught" on its own exactly when
            // there is no photograph doing it.
            val loud = tileWearsLoudTick(
                state = tileState,
                showingSilhouette = imageFailed,
            )
            if (species.shinyCount > 0) {
                Sparkle(
                    Modifier.align(Alignment.TopEnd).padding(4.dp)
                        .clip(CircleShape).background(colors.warnSoft).padding(2.dp),
                    description = "Caught, Shiny",
                )
            } else Text(
                text = "✓",
                style = if (loud) {
                    MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.labelSmall
                },
                // On the filled tick the ground is the accent green, so the mark itself
                // takes the page colour — which keeps it legible in both themes, where a
                // white one would vanish against the lighter green of the dark palette.
                color = if (loud) colors.bg else colors.ok,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(if (loud) colors.ok else colors.accentSoft)
                    .padding(
                        horizontal = if (loud) 7.dp else 5.dp,
                        vertical = if (loud) 2.dp else 1.dp,
                    ),
            )
        }
        val rating = species.bestRatingHalfStars
        if (rating != null || species.taxClass == TaxClass.INSECT || species.tracksSex) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
            ) {
                if (rating != null) {
                    RatingStars(
                        rating,
                        modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        starSize = 12.dp,
                        filled = Color(0xFFFFD977),
                        empty = Color.White,
                    )
                }
                if (species.taxClass == TaxClass.INSECT) {
                    InsectStageBadges(species.recordedInsectStages)
                }
                if (species.tracksSex) SightingSexBadges(species.recordedSexes)
            }
        }
    }
}

/** `.linkrow` — the outbound "Learn more" row; disabled-looking when there is no URL. */
@Composable
fun LinkRow(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, colors.rule, RoundedCornerShape(10.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) colors.accent else colors.faint,
        )
        Text(
            text = "↗",
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) colors.accent else colors.faint,
        )
    }
}

/** The color and shape mark the date as metadata. */
@Composable
fun CaughtChip(dateLabel: String, modifier: Modifier = Modifier) {
    Text(
        text = dateLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = DexTheme.colors.ok,
        modifier = modifier
            .clearAndSetSemantics { contentDescription = "First seen $dateLabel" }
            .clip(CircleShape)
            .background(DexTheme.colors.accentSoft)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** `.sci` — the italic scientific name under a species title. */
@Composable
fun ScientificName(name: String, modifier: Modifier = Modifier) {
    Text(
        text = name,
        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
        color = DexTheme.colors.muted,
        modifier = modifier,
    )
}

/** D41's dimming: the colour drained out of an uncaught tile's picture, and most of its weight. */
