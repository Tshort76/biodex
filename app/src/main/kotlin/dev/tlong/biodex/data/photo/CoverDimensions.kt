package dev.tlong.biodex.data.photo

import android.graphics.BitmapFactory
import dev.tlong.biodex.domain.SpeciesSummary
import java.io.File

/** Read only JPEG bounds off the main thread. Relinking can replace a file in place. */
class CoverDimensions(private val filesDir: File) {
    private data class Bounds(val modified: Long, val width: Int, val height: Int)
    private val cache = mutableMapOf<String, Bounds>()

    fun withAspect(row: SpeciesSummary): SpeciesSummary {
        val path = row.thumbPath ?: return row
        if (!row.caught || (!row.preferOwnPhoto && row.sketchId != null)) return row
        val file = ownedFile(filesDir, path)
        val modified = file.lastModified()
        val bounds = cache[path]?.takeIf { it.modified == modified } ?: run {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) return row
            Bounds(modified, options.outWidth, options.outHeight).also { cache[path] = it }
        }
        val crop = row.coverFraming?.crop(bounds.width, bounds.height)
        return row.copy(coverAspect = (crop?.width ?: bounds.width).toFloat() / (crop?.height ?: bounds.height))
    }
}
