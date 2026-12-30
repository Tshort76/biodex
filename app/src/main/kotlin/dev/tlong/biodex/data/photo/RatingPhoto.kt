package dev.tlong.biodex.data.photo

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import dev.tlong.biodex.domain.PhotoRatingSuggestion
import dev.tlong.biodex.domain.suggestPhotoRating
import kotlin.math.roundToInt

private const val RATING_LONG_EDGE_PX = 1024

/** The editor displays the same oriented pixels that the scorer reads. */
internal fun decodeRatingPhoto(resolver: ContentResolver, uri: String): Bitmap? =
    runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, Uri.parse(uri))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            val longEdge = maxOf(info.size.width, info.size.height)
            if (longEdge > RATING_LONG_EDGE_PX) {
                val scale = RATING_LONG_EDGE_PX.toFloat() / longEdge
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
            }
        }
    }.getOrNull()

internal fun analyzeRatingPhoto(
    bitmap: Bitmap,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
): PhotoRatingSuggestion {
    val x = (left * bitmap.width).roundToInt().coerceIn(0, bitmap.width - 1)
    val y = (top * bitmap.height).roundToInt().coerceIn(0, bitmap.height - 1)
    val width = (right * bitmap.width).roundToInt().coerceIn(x + 1, bitmap.width) - x
    val height = (bottom * bitmap.height).roundToInt().coerceIn(y + 1, bitmap.height) - y
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, x, y, width, height)
    val luminance = ByteArray(pixels.size) { index ->
        val argb = pixels[index]
        val red = (argb shr 16) and 255
        val green = (argb shr 8) and 255
        val blue = argb and 255
        ((54 * red + 183 * green + 19 * blue) shr 8).toByte()
    }
    return suggestPhotoRating(luminance, width, height)
}
