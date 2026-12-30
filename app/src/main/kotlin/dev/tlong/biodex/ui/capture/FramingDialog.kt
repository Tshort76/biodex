package dev.tlong.biodex.ui.capture

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.tlong.biodex.data.photo.decodeRatingPhoto
import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.ui.theme.DexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun FramingPreview(photo: Bitmap, frame: PhotoFraming, modifier: Modifier) {
    val image = remember(photo) { photo.asImageBitmap() }
    Canvas(modifier.background(DexTheme.colors.silBg)) {
        val crop = frame.crop(image.width, image.height)
        val scale = size.minDimension / maxOf(crop.width, crop.height)
        val w = (crop.width * scale).roundToInt().coerceAtLeast(1)
        val h = (crop.height * scale).roundToInt().coerceAtLeast(1)
        drawImage(
            image, srcOffset = IntOffset(crop.left, crop.top), srcSize = IntSize(crop.width, crop.height),
            dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
            dstSize = IntSize(w, h),
        )
    }
}

@Composable
internal fun FramingDialog(
    photoUri: String,
    initial: PhotoFraming?,
    onDismiss: () -> Unit,
    onSave: (PhotoFraming?) -> Unit,
    preview: Bitmap? = null,
) {
    val resolver = LocalContext.current.contentResolver
    val colors = DexTheme.colors
    var encoded by rememberSaveable(photoUri) { mutableStateOf(initial?.encode()) }
    fun current() = PhotoFraming.decode(encoded) ?: PhotoFraming.Original
    var bitmap by remember(photoUri) { mutableStateOf(preview) }
    var failed by remember(photoUri) { mutableStateOf(false) }
    LaunchedEffect(photoUri) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) { decodeRatingPhoto(resolver, photoUri) }
            failed = bitmap == null
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = colors.bg, contentColor = colors.fg, shape = RoundedCornerShape(20.dp),
            modifier = Modifier.padding(12.dp).widthIn(max = 420.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Frame for BioDex", style = MaterialTheme.typography.titleLarge)
                Text("Pinch to zoom · Drag to move · Double-tap to reset",
                    style = MaterialTheme.typography.bodySmall, color = colors.muted,
                    modifier = Modifier.padding(vertical = 8.dp))
                val photo = bitmap
                if (photo != null) {
                    FramingPreview(photo, current(), Modifier.weight(1f, fill = false).aspectRatio(1f)
                        .pointerInput(photo) { detectTapGestures(onDoubleTap = { encoded = null }) }
                        .pointerInput(photo) {
                            detectTransformGestures { center, pan, zoom, _ ->
                                val side = minOf(size.width, size.height).toFloat()
                                encoded = current().move(photo.width, photo.height, zoom,
                                    pan.x / side, pan.y / side,
                                    (center.x - size.width / 2f) / side,
                                    (center.y - size.height / 2f) / side).encode()
                            }
                        })
                    Slider(value = current().zoom, valueRange = 1f..PhotoFraming.MAX_ZOOM,
                        onValueChange = { zoom ->
                            val frame = current()
                            encoded = frame.move(photo.width, photo.height, zoom / frame.zoom, 0f, 0f).encode()
                        })
                } else {
                    Text(if (failed) "Couldn’t open this photo." else "Opening photo…")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { encoded = null }) { Text("Reset") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(enabled = photo != null, onClick = { onSave(PhotoFraming.decode(encoded)) }) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
