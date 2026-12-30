package dev.tlong.biodex.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/** A linked photo in registration order, for regional photography statistics. */
data class RatedPhoto(val speciesId: String, val halfStars: Int)

internal const val MAX_RATING_HALF_STARS = 6

internal fun validRatingHalfStars(value: Int?): Int? =
    value?.takeIf { it in 1..MAX_RATING_HALF_STARS }

internal data class PhotoRatingSuggestion(val halfStars: Int, val feedback: String, val cap: Int = 6)

/** Compare the narrow edge to a wider one and look for the same edge on adjacent lines.
 * A sharp step survives both checks. Noise and fine repeating patterns usually do not. */
internal fun suggestPhotoRating(luminance: ByteArray, width: Int, height: Int): PhotoRatingSuggestion {
    require(width > 0 && height > 0 && luminance.size == width * height)
    fun value(i: Int) = luminance[i].toInt() and 255

    var clipped = 0
    var strength = 0.0
    var coherent = 0.0
    var detail = 0.0
    val size = minOf(width, height)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val i = y * width + x
            if (value(i) <= 12 || value(i) >= 248) clipped++
            if (x < 2 || y < 2 || x >= width - 2 || y >= height - 2) continue

            val dx = value(i + 1) - value(i - 1)
            val dy = value(i + width) - value(i - width)
            val horizontal = abs(dx) >= abs(dy)
            val step = if (horizontal) 1 else width
            val along = if (horizontal) width else 1
            val edge = if (horizontal) dx else dy
            if (abs(edge) < 24) continue

            // The subject box often includes foliage or a horizon near its boundary.
            val centrality = minOf(
                minOf(x, width - 1 - x).toDouble() / width,
                minOf(y, height - 1 - y).toDouble() / height,
            )
            val weight = (centrality * 4).coerceAtMost(1.0)
            val signal = abs(edge) * weight * weight * weight
            strength += signal
            val wide = value(i + 2 * step) - value(i - 2 * step)
            if (edge * wide <= 0) continue
            // A diagonal edge can move one pixel sideways in the next scanline.
            val before = value(i - along + 2 * step) - value(i - along - 2 * step)
            val after = value(i + along + 2 * step) - value(i + along - 2 * step)
            val agreement = minOf(before.toDouble() / edge, after.toDouble() / edge).coerceIn(0.0, 1.0)
            coherent += signal * agreement
            val sharp = (abs(edge.toDouble() / wide) * 2 - 1).coerceIn(0.0, 1.0)
            detail += signal * agreement * sharp
        }
    }

    val clipping = clipped.toDouble() / luminance.size
    val exposure = (1 - clipping / 0.7).coerceIn(0.0, 1.0)
    val consistency = coherent / strength.coerceAtLeast(1.0)
    val sharpness = (detail / strength.coerceAtLeast(1.0) / 0.55).coerceIn(0.0, 1.0)
    val subjectSize = (size / 120.0).coerceAtMost(1.0)
    val quality = 0.55 * sharpness + 0.30 * exposure + 0.15 * subjectSize
    val cap = when {
        clipping > 0.97 -> 1
        clipping > 0.80 || sharpness < 0.08 || consistency < 0.15 -> 2
        size < 20 || sharpness < 0.30 -> 3
        else -> MAX_RATING_HALF_STARS
    }
    val feedback = when {
        clipping > 0.40 -> "Lost detail in shadows or highlights"
        size < 40 -> "Small subject in the frame"
        strength > 0 && consistency < 0.15 -> "Noise or fine texture obscures detail"
        sharpness < 0.30 -> "Soft subject detail"
        sharpness < 0.65 -> "Some clear subject detail"
        else -> "Crisp subject detail"
    }
    // Reserve the extra distinction for manual Shiny marks. Keep lower bands and safety caps.
    val stars = if (quality >= 0.82) MAX_RATING_HALF_STARS
        else 1 + (quality * (MAX_RATING_HALF_STARS - 1)).roundToInt()
    return PhotoRatingSuggestion(stars.coerceIn(1, cap), feedback, cap)
}

/** Learn the owner's typical correction to the raw score. Keep only a count and rolling mean. */
internal data class RatingCalibration(val samples: Int = 0, val bias: Float = 0f) {
    fun learn(raw: Int, chosen: Int): RatingCalibration {
        val n = (samples + 1).coerceAtMost(20)
        val delta = (chosen - raw).coerceIn(-2, 2)
        return RatingCalibration(n, bias + (delta - bias) / n)
    }

    fun adjust(score: PhotoRatingSuggestion): PhotoRatingSuggestion {
        if (samples < 6 || abs(bias) < 0.5f) return score
        val adjusted = score.halfStars + if (bias > 0) 1 else -1
        return score.copy(halfStars = adjusted.coerceIn(1, score.cap))
    }
}
