package dev.tlong.biodex.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.tlong.biodex.R
import dev.tlong.biodex.domain.CoverChoice
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.ui.common.CaughtChip
import dev.tlong.biodex.ui.common.SpeciesCover
import dev.tlong.biodex.ui.common.TileImage
import dev.tlong.biodex.ui.common.photoZoom
import dev.tlong.biodex.ui.common.tileImageSources
import dev.tlong.biodex.ui.theme.DexTheme
import java.io.File

@Composable
internal fun SpeciesHero(
    detail: SpeciesDetail,
    rows: List<SightingRow>,
    filesDir: String,
    onChooseCover: (CoverChoice) -> Unit,
    onTrackSex: (Boolean) -> Unit,
    onMerged: () -> Unit,
) {
    val species = detail.summary
    val browser = LocalUriHandler.current
    val referenceUrl = referencePhotosUrl(detail.imageUrl, species.scientificName, species.commonName)
    var viewingReference by rememberSaveable(species.id, referenceUrl) { mutableStateOf(false) }
    var current by remember(species.id) { mutableStateOf<TileImage?>(null) }
    var expanded by remember(species.id) { mutableStateOf(false) }
    var merging by rememberSaveable(species.id) { mutableStateOf(false) }
    var picking by rememberSaveable(species.id) { mutableStateOf(false) }
    val colors = DexTheme.colors
    var menuOpen by rememberSaveable(species.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val photoRow = rows.firstOrNull { it.thumbPath != null && it.thumbPath == species.thumbPath }
        ?: rows.firstOrNull { it.hasPhoto || it.originalUri != null }
    var gallery by rememberSaveable(species.id) { mutableStateOf<String?>(null) }
    var open by rememberSaveable(species.id) { mutableStateOf(false) }
    SpeciesCover(
        species = species,
        grid = false,
        modifier = Modifier.fillMaxWidth().height(184.dp).clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = "View cover") {
                if (current is TileImage.OwnThumbnail && photoRow != null) gallery = photoRow.captureId
                else open = true
            },
    ) { visible ->
        // Follow the actual cover when loading a preferred source fails.
        SideEffect { current = visible }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                species.commonName,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.fg,
                modifier = Modifier.weight(1f, fill = false),
            )
            species.caughtAt?.let { CaughtChip(formatCaughtDate(it), Modifier.padding(start = 8.dp)) }
        }
        Box {
            IconButton(onClick = {
                expanded = false
                menuOpen = true
            }) {
                Text(
                    "⋯",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.accent,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = "Species options" }
                        .background(if (menuOpen) colors.accentSoft else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(20.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = colors.card,
            ) {
                val canTrackSex = species.kingdom == Kingdom.ANIMAL && species.sexingHint == null
                val canMerge = species.source == SpeciesSource.USER
                val grouped = canTrackSex || canMerge
                // SpeciesCover has already skipped any failed sources before the visible one.
                val available = tileImageSources(species).dropWhile { it != current }
                val photo = current is TileImage.OwnThumbnail
                val hasPhotos = rows.any { it.hasPhoto }
                val selection = when {
                    current is TileImage.Sketch -> "Sketch"
                    !photo -> "Silhouette"
                    species.coverCaptureId == null -> "Highest-rated photo"
                    else -> "Selected sighting"
                }
                DropdownMenuItem(
                    text = {
                        Column {
                            Text("Display", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                            if (!expanded) Text(selection, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                        }
                    },
                    trailingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_back_chevron),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp).rotate(if (expanded) 90f else -90f),
                            tint = colors.accent,
                        )
                    },
                    modifier = Modifier.semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" },
                    onClick = { expanded = !expanded },
                )
                if (expanded) {
                    CoverOption("Sketch", available.any { it is TileImage.Sketch }, current is TileImage.Sketch) {
                        menuOpen = false
                        onChooseCover(CoverChoice.Sketch)
                    }
                    CoverOption("Highest-rated photo", hasPhotos, photo && species.coverCaptureId == null) {
                        menuOpen = false
                        onChooseCover(CoverChoice.HighestRated)
                    }
                    CoverOption("Choose a sighting", hasPhotos, photo && species.coverCaptureId != null) {
                        menuOpen = false
                        picking = true
                    }
                }
                HorizontalDivider(color = colors.rule)
                MenuHeading("Links")
                val link = entryLinkUrl(detail)
                MenuLink(infoLinkLabel(link)) {
                    menuOpen = false
                    browser.openUri(link)
                }
                if (photoRow != null) {
                    MenuLink("Browse all photos") {
                        menuOpen = false
                        gallery = photoRow.captureId
                    }
                    photoRow.originalUri?.let { uri ->
                        MenuLink("Open in Google Photos") {
                            menuOpen = false
                            openGooglePhotos(context, uri)
                        }
                    }
                }
                MenuLink("Reference photo") {
                    menuOpen = false
                    if (referenceUrl == detail.imageUrl) viewingReference = true else browser.openUri(referenceUrl)
                }
                if (grouped) {
                    HorizontalDivider(color = colors.rule)
                    MenuHeading("Species")
                }
                if (canTrackSex) {
                    DropdownMenuItem(
                        text = { Text("Sexual dimorphism", color = colors.fg) },
                        trailingIcon = { Switch(checked = species.tracksSex, onCheckedChange = null) },
                        modifier = Modifier.semantics { toggleableState = ToggleableState(species.tracksSex) },
                        onClick = { onTrackSex(!species.tracksSex) },
                    )
                }
                if (canMerge) {
                    DropdownMenuItem(
                        text = { Text("Merge duplicate", color = colors.fg) },
                        onClick = {
                            menuOpen = false
                            merging = true
                        },
                    )
                }
            }
        }
    }
    if (viewingReference) {
        ReferencePhotoDialog(detail, referenceUrl) { viewingReference = false }
    }
    if (merging) {
        MergeDuplicateDialog(species, onDismiss = { merging = false }, onMerged = onMerged)
    }
    if (picking) {
        val dir = File(filesDir)
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Choose a sighting") },
            text = {
                LazyColumn {
                    items(rows.filter { it.hasPhoto }, key = { it.captureId }) { row ->
                        SightingItem(
                            row, dir,
                            marker = if (species.preferOwnPhoto && row.captureId == species.coverCaptureId) "✓" else "",
                        ) { id ->
                            picking = false
                            onChooseCover(CoverChoice.Sighting(id))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { picking = false }) { Text("Cancel") }
            },
        )
    }
    gallery?.let { PhotoGallery(it) { gallery = null } }
    if (open) {
        Dialog(onDismissRequest = { open = false }) {
            Surface(shape = RoundedCornerShape(16.dp), color = colors.bg) {
                Column {
                    TextButton(onClick = { open = false }, modifier = Modifier.align(Alignment.End)) {
                        Text("Done", color = colors.accent)
                    }
                    SpeciesCover(species, grid = false, modifier = Modifier.fillMaxWidth().aspectRatio(1f).photoZoom(species.id))
                }
            }
        }
    }
}

@Composable
private fun MenuLink(label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = DexTheme.colors.accent, textDecoration = TextDecoration.Underline) },
        onClick = onClick,
    )
}

@Composable
private fun MenuHeading(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = DexTheme.colors.accent,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
    )
}

@Composable
private fun CoverOption(label: String, enabled: Boolean, active: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        enabled = enabled,
        modifier = Modifier.semantics { selected = active },
        trailingIcon = { if (active) Text("✓", color = DexTheme.colors.accent) },
        onClick = onClick,
    )
}
