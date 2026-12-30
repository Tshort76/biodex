package dev.tlong.biodex.ui.detail

import dev.tlong.biodex.ui.common.framedModel
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.tlong.biodex.data.photo.ownedFileModel
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.tlong.biodex.ui.common.RatingStars
import dev.tlong.biodex.ui.common.label
import dev.tlong.biodex.ui.common.Sparkle
import dev.tlong.biodex.ui.theme.DexTheme
import java.io.File

private const val PREVIEW_ROWS = 3

@Composable
internal fun SightingsList(
    speciesId: String,
    rows: List<SightingRow>,
    filesDir: String,
    onOpen: (String) -> Unit,
) {
    val colors = DexTheme.colors
    var expanded by rememberSaveable(speciesId) { mutableStateOf(false) }
    val dir = File(filesDir)
    for (row in if (expanded) rows else rows.take(PREVIEW_ROWS)) {
        SightingItem(row, dir, onOpen = onOpen)
    }
    if (rows.size > PREVIEW_ROWS) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Text(if (expanded) "Show fewer" else "Show all ${rows.size} sightings", color = colors.accent)
        }
    }
}

@Composable
internal fun SightingItem(
    row: SightingRow,
    dir: File,
    marker: String = "›",
    onOpen: (String) -> Unit,
) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clickable { onOpen(row.captureId) }.padding(vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(colors.codeBg),
        ) {
            if (row.hasPhoto) {
                AsyncImage(
                    model = framedModel(ownedFileModel(dir, row.thumbPath), row.framing),
                    contentDescription = null,
                    contentScale = if (row.framing == null) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier.size(64.dp),
                )
            } else {
                Text("📍", style = MaterialTheme.typography.titleLarge)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.whenText, style = MaterialTheme.typography.labelLarge, color = colors.fg)
            Text(
                listOfNotNull(
                    row.whereText ?: "Place not recorded",
                    row.insectStage?.label,
                    row.sex?.label,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
            if (!row.hasPhoto) {
                Text("No photo", style = MaterialTheme.typography.labelSmall, color = colors.muted)
            } else {
                row.ratingHalfStars?.let { RatingStars(it, starSize = 15.dp) }
            }
        }
        if (row.shiny) Sparkle()
        Text(marker, color = colors.muted, style = MaterialTheme.typography.titleLarge)
    }
    HorizontalDivider(color = colors.rule)
}
