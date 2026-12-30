package dev.tlong.biodex.ui.common

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize

internal fun panLimit(size: Int, scale: Float) = size * (scale - 1f) / 2f

/** Leave one-finger swipes to the pager and vertical scroll until magnified. */
internal fun Modifier.photoZoom(source: Any?) = composed {
    key(source) {
        var scale by remember { mutableFloatStateOf(1f) }
        var pan by remember { mutableStateOf(Offset.Zero) }
        var bounds by remember { mutableStateOf(IntSize.Zero) }
        fun adjust(factor: Float, delta: Offset) {
            val next = (scale * factor).coerceIn(1f, 6f)
            val moved = pan * (next / scale) + delta
            val x = panLimit(bounds.width, next)
            val y = panLimit(bounds.height, next)
            pan = Offset(moved.x.coerceIn(-x, x), moved.y.coerceIn(-y, y))
            scale = next
        }
        val transform = rememberTransformableState { centroid, zoom, move, _ ->
            val center = Offset(bounds.width / 2f, bounds.height / 2f)
            val factor = (scale * zoom).coerceIn(1f, 6f) / scale
            adjust(factor, move + (center - centroid) * (factor - 1f))
        }
        clipToBounds().onSizeChanged { bounds = it }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { point ->
                    if (scale > 1f) adjust(0f, Offset.Zero)
                    else adjust(2f, Offset(size.width / 2f, size.height / 2f) - point)
                })
            }
            .transformable(state = transform, canPan = { scale > 1f })
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = pan.x
                translationY = pan.y
            }
    }
}
