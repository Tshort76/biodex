package dev.tlong.biodex.ui.capture

import dev.tlong.biodex.data.usage.Action
import dev.tlong.biodex.appContainer
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.data.photo.analyzeRatingPhoto
import dev.tlong.biodex.data.photo.decodeRatingPhoto
import dev.tlong.biodex.domain.PhotoRatingSuggestion
import dev.tlong.biodex.ui.common.RatingStarPicker
import dev.tlong.biodex.ui.common.ratingLabel
import dev.tlong.biodex.ui.common.ratingMeaning
import dev.tlong.biodex.ui.theme.DexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val wholePhoto = Rect(0f, 0f, 1f, 1f)

@Composable
internal fun PhotoRatingDialog(
    photoUri: String,
    onDismiss: () -> Unit,
    onSave: (Int, PhotoFraming?) -> Unit,
    offerFraming: Boolean = true,
    initialHalfStars: Int? = null,
    sightingOptions: @Composable () -> Unit = {},
) {
    val colors = DexTheme.colors
    val context = LocalContext.current
    val resolver = context.contentResolver
    var bitmap by remember(photoUri) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(photoUri) { mutableStateOf(false) }
    LaunchedEffect(photoUri, resolver) {
        bitmap = withContext(Dispatchers.IO) { decodeRatingPhoto(resolver, photoUri) }
        failed = bitmap == null
    }

    var boxCoordinates by rememberSaveable(photoUri) { mutableStateOf<FloatArray?>(null) }
    var manualRating by rememberSaveable(photoUri) { mutableStateOf<Int?>(null) }
    var submitted by remember(photoUri) { mutableStateOf(false) }
    val box = remember(boxCoordinates) {
        boxCoordinates?.let { Rect(it[0], it[1], it[2], it[3]) }
    }
    var scored by remember(photoUri) { mutableStateOf<Pair<Rect, PhotoRatingSuggestion>?>(null) }
    val photo = bitmap
    LaunchedEffect(photo, box) {
        if (photo != null && box != null) {
            val suggestion = withContext(Dispatchers.Default) {
                analyzeRatingPhoto(photo, box.left, box.top, box.right, box.bottom)
            }
            scored = box to suggestion
        }
    }
    val preferences = context.appContainer.ratingPreferences
    val raw = scored?.takeIf { it.first == box }?.second
    val suggestion = raw?.let { preferences.calibration.adjust(it) }
    val rating = manualRating ?: initialHalfStars ?: suggestion?.halfStars
    var frameText by rememberSaveable(photoUri) { mutableStateOf<String?>(null) }
    var editingFrame by rememberSaveable(photoUri) { mutableStateOf(false) }
    val frame = PhotoFraming.decode(frameText)
    val selectBox: (Rect) -> Unit = { selected ->
        if (initialHalfStars == null) manualRating = null
        if (offerFraming && photo != null) {
            frameText = PhotoFraming.suggest(photo.width, photo.height,
                selected.left, selected.top, selected.right, selected.bottom).encode()
        }
        boxCoordinates = floatArrayOf(selected.left, selected.top, selected.right, selected.bottom)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = colors.bg,
            contentColor = colors.fg,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp)
                .widthIn(max = 420.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("Rate photo", style = MaterialTheme.typography.titleLarge)
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (photo == null) {
                        Text(
                            if (failed) "Couldn’t open this photo." else "Opening photo…",
                            color = if (failed) colors.warn else colors.muted,
                        )
                    } else {
                        Text(
                            if (initialHalfStars == null) "Drag a box around the subject."
                            else "For a new suggestion, drag a box around the subject.",
                            color = colors.muted,
                        )
                        SubjectPhoto(photo, box, selectBox)
                        TextButton(
                            onClick = { selectBox(wholePhoto) },
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text("Use whole photo")
                        }
                        if (offerFraming && box != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FramingPreview(photo, frame ?: PhotoFraming.Original, Modifier.size(64.dp))
                                TextButton(onClick = { editingFrame = true }) { Text("Adjust framing") }
                            }
                            if (editingFrame) {
                                FramingDialog(photoUri, frame, preview = photo,
                                    onDismiss = { editingFrame = false },
                                    onSave = {
                                        frameText = it?.encode()
                                        editingFrame = false
                                    })
                            }
                        }
                        if (box != null) {
                            Text(
                                if (suggestion == null) "Scoring…" else {
                                    val label = ratingLabel(suggestion.halfStars)
                                    val source = if (suggestion == raw) "Suggested" else "Personalized"
                                    "$source: $label · ${suggestion.feedback}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                    }
                    if (rating != null) {
                        RatingStarPicker(
                            rating,
                            onSelect = { manualRating = it },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                        Text(
                            "${ratingLabel(rating)} · ${ratingMeaning(rating)}",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                        Text(
                            "Tap the left or right half of a star.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                    if (!failed) sightingOptions()
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            if (!submitted && rating != null) {
                                submitted = true
                                if (initialHalfStars == null && suggestion != null) {
                                    context.appContainer.usage.record(
                                        if (rating == suggestion.halfStars) Action.RATING_ACCEPTED
                                        else Action.RATING_ADJUSTED,
                                    )
                                }
                                if (raw != null && (initialHalfStars == null || manualRating != null)) {
                                    preferences.learn(raw.halfStars, rating)
                                }
                                onSave(rating, frame)
                            }
                        },
                        enabled = rating != null && (initialHalfStars != null || suggestion != null) && !submitted,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.bg,
                        ),
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectPhoto(
    bitmap: Bitmap,
    box: Rect?,
    onSelect: (Rect) -> Unit,
) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var dragBox by remember(bitmap) { mutableStateOf<Rect?>(null) }
    val select by rememberUpdatedState(onSelect)
    val aspect = bitmap.width.toFloat() / bitmap.height
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth, 250.dp * aspect)
        Box(
            Modifier.size(width, width / aspect)
                .clip(RoundedCornerShape(10.dp))
                .pointerInput(bitmap) {
                    var start = Offset.Zero
                    detectDragGestures(
                        onDragStart = { start = it },
                        onDragEnd = {
                            dragBox?.takeIf {
                                it.width * size.width >= 4.dp.toPx() && it.height * size.height >= 4.dp.toPx()
                            }?.let(select)
                            dragBox = null
                        },
                        onDragCancel = { dragBox = null },
                    ) { change, _ ->
                        change.consume()
                        val end = change.position
                        val left = (minOf(start.x, end.x) / size.width).coerceIn(0f, 1f)
                        val top = (minOf(start.y, end.y) / size.height).coerceIn(0f, 1f)
                        val right = (maxOf(start.x, end.x) / size.width).coerceIn(0f, 1f)
                        val bottom = (maxOf(start.y, end.y) / size.height).coerceIn(0f, 1f)
                        dragBox = Rect(left, top, right, bottom)
                    }
                },
        ) {
            Image(
                bitmap = image,
                contentDescription = "Photo to score",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.matchParentSize(),
            )
            Canvas(Modifier.matchParentSize()) {
                val selected = dragBox ?: box ?: return@Canvas
                val left = size.width * selected.left
                val right = size.width * selected.right
                val top = size.height * selected.top
                val bottom = size.height * selected.bottom
                val shade = Color.Black.copy(alpha = 0.36f)
                drawRect(shade, size = Size(size.width, top))
                drawRect(shade, Offset(0f, bottom), Size(size.width, size.height - bottom))
                drawRect(shade, Offset(0f, top), Size(left, bottom - top))
                drawRect(shade, Offset(right, top), Size(size.width - right, bottom - top))
                drawRect(
                    Color.Black.copy(alpha = 0.65f),
                    Offset(left, top),
                    Size(right - left, bottom - top),
                    style = Stroke(4.dp.toPx()),
                )
                drawRect(
                    Color.White,
                    Offset(left, top),
                    Size(right - left, bottom - top),
                    style = Stroke(2.dp.toPx()),
                )
            }
        }
    }
}
