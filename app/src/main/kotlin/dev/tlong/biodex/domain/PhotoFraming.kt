package dev.tlong.biodex.domain

import kotlin.math.roundToInt

/** Center in oriented image coordinates and magnification relative to fitting the long edge.
 * Null means the original framing. The same values work on both the original and thumbnail.
 */
data class PhotoFraming(val x: Float, val y: Float, val zoom: Float) {
    init {
        require(x in 0f..1f && y in 0f..1f && zoom in 1f..MAX_ZOOM)
    }

    fun encode() = "$x,$y,$zoom"

    fun crop(width: Int, height: Int): Crop {
        val side = (maxOf(width, height) / zoom).roundToInt().coerceAtLeast(1)
        val w = minOf(width, side)
        val h = minOf(height, side)
        return Crop(
            (x * width - w / 2f).roundToInt().coerceIn(0, width - w),
            (y * height - h / 2f).roundToInt().coerceIn(0, height - h), w, h,
        )
    }

    /** Pan and focus are fractions of the square viewport, with focus relative to center. */
    fun move(width: Int, height: Int, scale: Float, panX: Float, panY: Float,
             focusX: Float = 0f, focusY: Float = 0f): PhotoFraming {
        val next = (zoom * scale).coerceIn(1f, MAX_ZOOM)
        fun axis(center: Float, length: Int, pan: Float, focus: Float): Float {
            val ratio = maxOf(width, height).toFloat() / length
            val half = minOf(.5f, ratio / (2 * next))
            return (center + ratio * (focus * (1 / zoom - 1 / next) - pan / next))
                .coerceIn(half, 1f - half)
        }
        return PhotoFraming(axis(x, width, panX, focusX), axis(y, height, panY, focusY), next)
    }

    data class Crop(val left: Int, val top: Int, val width: Int, val height: Int)

    companion object {
        const val MAX_ZOOM = 8f
        val Original = PhotoFraming(.5f, .5f, 1f)

        fun decode(text: String?): PhotoFraming? {
            val fields = text?.split(',') ?: return null
            if (fields.size != 3) return null
            val (x, y, zoom) = fields.map { it.toFloatOrNull() ?: return null }
            return if (x in 0f..1f && y in 0f..1f && zoom > 1f && zoom <= MAX_ZOOM)
                PhotoFraming(x, y, zoom) else null
        }

        fun suggest(width: Int, height: Int, left: Float, top: Float, right: Float, bottom: Float): PhotoFraming {
            val subject = maxOf((right - left) * width, (bottom - top) * height)
            val scale = (maxOf(width, height) / (subject.coerceAtLeast(1f) * 1.35f)).coerceIn(1f, MAX_ZOOM)
            return PhotoFraming((left + right) / 2, (top + bottom) / 2, scale)
                .move(width, height, 1f, 0f, 0f)
        }
    }
}
