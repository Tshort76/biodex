package dev.tlong.biodex.ui.photoviewer

import dev.tlong.biodex.ui.common.photoZoom
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.ui.capture.FramingDialog
import dev.tlong.biodex.ui.common.framedModel
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoReference
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.ui.capture.PhotoRatingDialog
import dev.tlong.biodex.ui.common.DexBackTextButton
import dev.tlong.biodex.ui.common.InsectStagePicker
import dev.tlong.biodex.ui.common.RatingStars
import dev.tlong.biodex.ui.common.SightingSexPicker
import dev.tlong.biodex.ui.theme.BioDexTheme
import dev.tlong.biodex.ui.common.ShinyToggle
import dev.tlong.biodex.ui.theme.DexTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhotoViewerScreen(
    state: PhotoViewerUiState,
    filesDir: String,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onUnlink: () -> Unit,
    onRelink: () -> Unit,
    onRetry: () -> Unit,
    attempt: Int = 0,
    onSetShiny: (Boolean) -> Unit,
    onSetSex: (SightingSex?) -> Unit,
    onSetInsectStage: (InsectStage?) -> Unit,
    onSetRating: (Int) -> Unit,
    onSetFraming: (PhotoFraming?) -> Unit = {},
    sightingPosition: String? = null,
) {
    val colors = DexTheme.colors
    var confirmingDelete by remember { mutableStateOf(false) }
    var confirmingUnlink by remember { mutableStateOf(false) }

    Scaffold(containerColor = colors.bg) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DexBackTextButton(label = "Back", onBack = onBack, color = colors.fg)
                sightingPosition?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = colors.muted)
                }
            }

            val capture = state.capture
            if (capture == null) {
                Text(
                    text = if (state.loading) "Loading…" else "That sighting is no longer in the dex.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.faint,
                )
                return@Column
            }

            val sources = remember(capture.photo, filesDir) { viewingSources(capture, File(filesDir)) }
            var index by remember(capture.id, sources, attempt) { mutableIntStateOf(0) }
            val source = sources.getOrNull(index)
            val frame = capture.metadata.framing
            var original by rememberSaveable(capture.id, frame?.encode()) { mutableStateOf(false) }
            var adjusting by rememberSaveable(capture.id) { mutableStateOf(false) }
            PhotoFrame(
                framing = frame.takeUnless { original },
                state = state,
                source = source,
                onError = { index++ },
            )

            if (state.hasPhoto && source != null) {
                Row {
                    TextButton(onClick = { adjusting = true }) { Text("Adjust framing") }
                    if (frame != null) {
                        TextButton(onClick = { original = !original }) {
                            Text(if (original) "View framed" else "View uncropped")
                        }
                    }
                }
                if (adjusting) {
                    FramingDialog(source, frame, onDismiss = { adjusting = false }, onSave = {
                        adjusting = false
                        original = false
                        onSetFraming(it)
                    })
                }
            }
            if (state.hasPhoto && source == null) {
                Text("Couldn’t open this photo. Your sighting is safe.", color = colors.warn)
                ActionRow(label = "Re-link photo", emphasised = true, onClick = onRelink)
                ActionRow(label = "Try again", emphasised = false, onClick = onRetry)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = state.speciesName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.fg,
                    modifier = Modifier.weight(1f),
                )
                ShinyToggle(capture.id, capture.metadata.shiny, onSetShiny)
            }
            Text(
                text = listOfNotNull(
                    photoDateFormat.format(Date(capture.takenAt)),
                    capture.locationLabel,
                    capture.lat?.let { lat ->
                        capture.lng?.let { lng -> "%.4f, %.4f".format(lat, lng) }
                    },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
            capture.note?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.fg)
            }

            var editingRating by rememberSaveable(capture.id, source) { mutableStateOf(false) }
            if (source != null || capture.ratingHalfStars != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    capture.ratingHalfStars?.let { RatingStars(it) }
                    if (source != null) {
                        TextButton(onClick = { editingRating = true }) {
                            Text(if (capture.ratingHalfStars == null) "Rate photo" else "Edit rating")
                        }
                    }
                }
            }
            if (editingRating && source != null) {
                PhotoRatingDialog(
                    photoUri = source,
                    initialHalfStars = capture.ratingHalfStars,
                    onDismiss = { editingRating = false },
                    offerFraming = false,
                    onSave = { rating, _ ->
                        editingRating = false
                        onSetRating(rating)
                    },
                )
            }

            if (state.tracksInsectStage) InsectStagePicker(capture.insectStage, onSelect = onSetInsectStage)
            if (state.canEditSex) SightingSexPicker(capture.sex, onSelect = onSetSex)

            // D61. The middle road between keeping and deleting: the sighting's date and place
            // stay, the species stays caught, and only the app's link to the photo goes.
            if (state.hasPhoto) {
                if (confirmingUnlink) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accentSoft)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = "Unlink the photo? The sighting keeps its date and place and " +
                                "${state.speciesName} stays caught. This removes the saved photo from " +
                                "BioDex and leaves your gallery unchanged.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accent,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionRow(
                                label = "Unlink",
                                emphasised = true,
                                onClick = {
                                    confirmingUnlink = false
                                    onUnlink()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ActionRow(
                                label = "Keep",
                                emphasised = false,
                                onClick = { confirmingUnlink = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    ActionRow(
                        label = "Unlink photo, keep the sighting",
                        emphasised = false,
                        onClick = { confirmingUnlink = true },
                    )
                }
            }

            if (confirmingDelete) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.stopSoft)
                        .padding(12.dp),
                ) {
                    Text(
                        text = when {
                            state.isLastCapture && state.hasPhoto ->
                                "This is the only sighting of ${state.speciesName}. Deleting it " +
                                    "reverts the species to uncaught. Your gallery photo is not " +
                                    "touched."
                            state.isLastCapture ->
                                "This is the only sighting of ${state.speciesName}. Deleting it " +
                                    "reverts the species to uncaught."
                            state.hasPhoto ->
                                "Delete this sighting and its saved photo from BioDex? Your gallery stays unchanged."
                            else -> "Delete this sighting? Its date and place go with it."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.stop,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionRow(
                            label = "Delete",
                            emphasised = true,
                            onClick = {
                                confirmingDelete = false
                                onDelete()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ActionRow(
                            label = "Keep",
                            emphasised = false,
                            onClick = { confirmingDelete = false },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                ActionRow(
                    label = "Delete this sighting",
                    emphasised = false,
                    onClick = { confirmingDelete = true },
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun PhotoFrame(
    state: PhotoViewerUiState,
    source: String?,
    onError: () -> Unit,
    framing: PhotoFraming?,
) {
    val colors = DexTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.silBg),
    ) {
        if (!state.hasPhoto) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "📍", style = MaterialTheme.typography.headlineLarge)
                Text(
                    text = "Sighting only — no photo kept",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            return@Box
        }
        if (source != null) {
            AsyncImage(
                model = framedModel(source, framing, full = true),
                contentDescription = state.speciesName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().photoZoom(source),
                onError = { onError() },
            )
        }
    }
}

@Composable
private fun ActionRow(
    label: String,
    emphasised: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DexTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, if (emphasised) colors.accent else colors.rule, RoundedCornerShape(10.dp))
            .background(if (emphasised) colors.accentSoft else colors.card)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (emphasised) colors.accent else colors.muted,
        )
    }
}

private val photoDateFormat = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())

private fun previewCapture() = Capture(
    id = "cap-1",
    speciesId = "western-screech-owl",
    photo = PhotoReference("content://media/external/images/1", "thumbnails/cap-1.jpg"),
    takenAt = 1_788_118_920_000L,
    locationLabel = "Shevlin Park, Bend",
    note = "Calling at dusk from the cavity in the big ponderosa.",
    createdAt = 1_788_118_920_000L,
)

@Preview(name = "Photo viewer — offline viewing", widthDp = 380, heightDp = 800)
@Composable
private fun PhotoViewerOfflinePreview() {
    BioDexTheme {
        PhotoViewerScreen(
            state = PhotoViewerUiState(
                capture = previewCapture(),
                speciesName = "Western Screech-Owl",
                speciesId = "western-screech-owl",
                isLastCapture = true,
                loading = false,
                canEditSex = true,
            ),
            filesDir = "/data/user/0/dev.tlong.biodex/files",
            onBack = {},
            onDelete = {},
            onUnlink = {},
            onRelink = {},
            onRetry = {},
            onSetShiny = {},
            onSetSex = {},
            onSetInsectStage = {},
            onSetRating = {},
        )
    }
}
