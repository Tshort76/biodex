package dev.tlong.biodex.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.photo.ownedFileModel
import dev.tlong.biodex.data.usage.Action
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.ui.theme.DexTheme

internal val GuidePaper = Color(0xFFFCF2DF)
internal const val INK_ALPHA = 0.56f

// Luminance followed by a warm wash and reduced contrast, matching the gallery.
internal fun inkFilter(color: Float): ColorFilter {
    val ink = floatArrayOf(
        .208f, .698f, .070f, 0f, 18f,
        .194f, .654f, .066f, 0f, 18f,
        .179f, .602f, .061f, 0f, 18f,
        0f, 0f, 0f, 1f, 0f,
    )
    for (i in ink.indices) {
        val identity = if (i % 6 == 0) 1f else 0f
        ink[i] += (identity - ink[i]) * color
    }
    return ColorFilter.colorMatrix(ColorMatrix(ink))
}

// The paper is baked into each WebP. Shade the image and its margins before drawing controls.
@Composable
internal fun BoxScope.SketchShade() {
    val shade = DexTheme.colors.sketchShade
    if (shade.alpha > 0f) Box(Modifier.matchParentSize().background(shade))
}

private val fadedInk = inkFilter(0f)

/** Both grid and hero use the same preference and advance on unreadable local files. */
@Composable
internal fun SpeciesCover(
    species: SpeciesSummary,
    grid: Boolean,
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.(TileImage?) -> Unit = {},
) {
    val context = LocalContext.current
    val sources = remember(species) { tileImageSources(species) }
    var index by remember(sources) { mutableIntStateOf(0) }
    val source = sources.getOrNull(index)
    val paper = source is TileImage.Sketch
    val dimmed = tileDrawsDimmed(tileStateFor(species))
    val colors = DexTheme.colors
    val bounds = if (grid) modifier.aspectRatio(1f) else modifier
    Box(
        bounds.background(if (paper) GuidePaper else colors.silBg),
        contentAlignment = Alignment.Center,
    ) {
        if (source == null) {
            SilhouetteIcon(
                silhouetteRes = species.silhouetteRes,
                taxClass = species.taxClass,
                size = if (grid) 56.dp else 120.dp,
                tint = if (species.caught) colors.accent else colors.sil,
            )
        } else key(source) {
            val model = when (source) {
                is TileImage.Sketch -> source.asset
                is TileImage.OwnThumbnail -> framedModel(
                    ownedFileModel(context.filesDir, source.path), species.coverFraming, full = !grid,
                )
            }
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.Center,
                colorFilter = if (dimmed) fadedInk else null,
                alpha = if (dimmed) INK_ALPHA else 1f,
                onError = {
                    context.appContainer.usage.record(Action.IMAGE_ERROR)
                    index++
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (paper) SketchShade()
        overlay(source)
    }
}
