package dev.tlong.biodex.ui.common

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Scale
import coil3.size.Size
import coil3.transform.Transformation
import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.data.photo.THUMBNAIL_LONG_EDGE_PX

/** Only crop decoded pixels. Keep the underlying gallery file and backup bytes intact. */
private class FrameCrop(private val frame: PhotoFraming) : Transformation() {
    override val cacheKey = "biodex-frame-v1-" + frame.encode()

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val crop = frame.crop(input.width, input.height)
        return Bitmap.createBitmap(input, crop.left, crop.top, crop.width, crop.height)
    }
}

@Composable
internal fun framedModel(uri: String?, framing: PhotoFraming?, full: Boolean = false): Any? {
    if (uri == null || (!full && framing == null)) return uri
    val context = LocalContext.current
    return remember(context, uri, framing, full) {
        val bound = if (full) THUMBNAIL_LONG_EDGE_PX else 640
        ImageRequest.Builder(context).data(uri).size(bound, bound).scale(Scale.FIT)
            .apply { if (framing != null) transformations(FrameCrop(framing)) }
            .build()
    }
}
