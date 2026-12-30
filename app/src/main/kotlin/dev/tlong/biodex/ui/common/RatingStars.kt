package dev.tlong.biodex.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.ui.theme.DexTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun ratingLabel(halfStars: Int): String = when (halfStars) {
    1 -> "½ star"
    2 -> "1 star"
    3 -> "1½ stars"
    4 -> "2 stars"
    5 -> "2½ stars"
    else -> "3 stars"
}

internal fun ratingMeaning(halfStars: Int): String = when (halfStars) {
    1 -> "Barely identifiable"
    2 -> "Identifiable, poor photo"
    3 -> "Decent sighting record"
    4 -> "Good photo"
    5 -> "Excellent photo"
    else -> "Showcase photo"
}

internal fun captureNote(personalBest: Int?) =
    personalBest?.let { "Personal best · ${ratingLabel(it)}" } ?: "+1 photo"

@Composable
internal fun RatingStars(
    halfStars: Int,
    modifier: Modifier = Modifier,
    starSize: Dp = 16.dp,
    filled: Color = DexTheme.colors.warn,
    empty: Color = DexTheme.colors.muted,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.clearAndSetSemantics {
            contentDescription = ratingLabel(halfStars)
        },
    ) {
        repeat(3) { index ->
            RatingStar(halfStars, index, filled, empty, Modifier.size(starSize))
        }
    }
}

@Composable
internal fun RatingStarPicker(
    halfStars: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DexTheme.colors
    Row(
        modifier = modifier.widthIn(max = 288.dp).fillMaxWidth().selectableGroup(),
    ) {
        repeat(3) { index ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                RatingStar(halfStars, index, colors.warn, colors.muted, Modifier.size(43.dp))
                Row(Modifier.matchParentSize()) {
                    for (half in 1..2) {
                        val value = index * 2 + half
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(
                                    selected = halfStars == value,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(value) },
                                )
                                .semantics { contentDescription = ratingLabel(value) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingStar(
    rating: Int,
    index: Int,
    filled: Color,
    empty: Color,
    modifier: Modifier,
) {
    val fraction = (rating - index * 2).coerceIn(0, 2) / 2f
    Canvas(modifier) {
        val radius = size.minDimension * 0.46f
        val star = Path().apply {
            repeat(10) { point ->
                val angle = (point * 36 - 90) * PI / 180
                val distance = if (point % 2 == 0) radius else radius * 0.46f
                val x = center.x + (distance * cos(angle)).toFloat()
                val y = center.y + (distance * sin(angle)).toFloat()
                if (point == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        if (fraction > 0f) {
            clipRect(right = size.width * fraction) { drawPath(star, filled) }
        }
        drawPath(star, if (fraction == 1f) filled else empty, style = Stroke(width = 1.25.dp.toPx()))
    }
}
