package dev.tlong.biodex.ui.addspecies

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.tlong.biodex.data.net.SpeciesCandidate
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.SpeciesField
import dev.tlong.biodex.domain.SpeciesFields
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.domain.defaultSilhouetteFor
import dev.tlong.biodex.ui.capture.PhotoRatingDialog
import dev.tlong.biodex.ui.common.AttributionLine
import dev.tlong.biodex.ui.common.InsectStagePicker
import dev.tlong.biodex.ui.common.PrimaryCta
import dev.tlong.biodex.ui.common.SectionHeader
import dev.tlong.biodex.ui.common.SilhouetteIcon
import dev.tlong.biodex.ui.theme.DexTheme

/** D69. "Did you mean #052 Western Tanager? Open it ›" — a suggestion, never a block. */
@Composable
internal fun NearMissLink(near: HeldSpecies, onOpen: () -> Unit) {
    Text(
        text = "Did you mean ${near.title}? Open it ›",
        style = MaterialTheme.typography.labelMedium,
        color = DexTheme.colors.accent,
        modifier = Modifier
            .padding(top = 6.dp)
            .clickable(onClick = onOpen),
    )
}

@Composable
internal fun CardBody(
    state: ConfirmSpeciesUiState.Card,
    onSelectCandidate: (Int) -> Unit,
    onToggleAlternatives: () -> Unit,
    onToggleEcosystem: (String) -> Unit,
    onToggleHandEditing: () -> Unit,
    onEditField: (String, (SpeciesFields) -> SpeciesFields) -> Unit,
    onToggleKingdom: () -> Unit,
    onSelectTaxClass: (TaxClass) -> Unit,
    onAccept: (SightingMetadata) -> Unit,
    onOpenExisting: () -> Unit,
) {
    val colors = DexTheme.colors

    // D73. A new species the lookup did not find is not added — the card says why and stops.
    val notFound = !state.isBackfill && !state.found && (state.lookupFailed || state.noMatch)
    if (state.lookupFailed || state.noMatch) {
        Text(
            text = when {
                !state.isBackfill && state.noMatch ->
                    "Nothing online matches “${state.typedName}” — check the spelling and search again."
                !state.isBackfill -> "Couldn't reach the lookup — try again when you're online."
                state.noMatch -> "Nothing in GBIF matches “${state.typedName}”. Fill in the details by hand."
                else -> "Could not reach the lookup services. Try again online, or fill in the details by hand."
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.warn,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.warnSoft)
                .padding(10.dp),
        )
    }

    if (notFound) {
        state.nearMiss?.let { near -> NearMissLink(near, onOpenExisting) }
        return
    }

    SectionHeader("Best match · GBIF")
    val best = state.selectedCandidate
    if (best != null) {
        CandidateRow(candidate = best, selected = true, onClick = {})
    } else {
        Text(
            text = state.fields.commonName,
            style = MaterialTheme.typography.titleSmall,
            color = colors.fg,
        )
    }

    state.alternativesLabel?.let { label ->
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.accent,
            modifier = Modifier
                .padding(vertical = 2.dp)
                .clickable(onClick = onToggleAlternatives),
        )
    }
    if (state.showAlternatives) {
        state.candidates.forEachIndexed { index, candidate ->
            if (index != state.selectedIndex) {
                CandidateRow(
                    candidate = candidate,
                    selected = false,
                    onClick = { onSelectCandidate(index) },
                )
            }
        }
    }

    EditableSectionHeader(
        label = "Image · Wikipedia",
        edited = state.isEdited(SpeciesField.IMAGE_URL),
        action = null,
    )
    MiniHero(state)

    EditableSectionHeader(
        label = state.habitatLabel,
        edited = state.isEdited(SpeciesField.HABITAT_TEXT),
        action = if (state.handEditing) null else "✎ edit" to onToggleHandEditing,
    )
    if (state.handEditing) {
        FieldEditor(
            value = state.fields.habitatText.orEmpty(),
            placeholder = "Where does it live?",
            onValueChange = { typed ->
                onEditField(SpeciesField.HABITAT_TEXT) { it.copy(habitatText = typed) }
            },
        )
    } else {
        Text(
            text = state.fields.habitatText ?: "No habitat text found — you can write your own.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (state.habitatFound) colors.fg else colors.faint,
        )
    }

    // Fungi always need a growth form. Animal class is editable by hand.
    if (state.isFungus || state.handEditing) {
        KindSection(
            state = state,
            onToggleKingdom = onToggleKingdom,
            onSelectTaxClass = onSelectTaxClass,
        )
    }

    SectionHeader("Ecosystems · optional")
    EcosystemChips(
        ecosystems = state.ecosystems,
        selected = state.selectedEcosystemIds,
        onToggle = onToggleEcosystem,
    )

    if (state.handEditing) {
        SectionHeader("Name and identity")
        FieldEditor(
            value = state.typedCommonName ?: state.fields.commonName,
            placeholder = "Common name",
            onValueChange = { typed ->
                onEditField(SpeciesField.COMMON_NAME) { it.copy(commonName = typed) }
            },
        )
        FieldEditor(
            value = (state.typedScientificName ?: state.fields.scientificName).orEmpty(),
            placeholder = "Scientific name",
            onValueChange = { typed ->
                onEditField(SpeciesField.SCIENTIFIC_NAME) {
                    it.copy(scientificName = typed.ifBlank { null })
                }
            },
        )
    }

    if (state.willBeDetailsPending && !state.isBackfill) {
        Text(
            text = "No match yet — the app tries again next time you're online.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.faint,
        )
    }

    val held = state.alreadyHeld
    if (held != null) {
        Text(
            text = "${held.title} is already in your dex.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.fg,
            modifier = Modifier.padding(top = 6.dp),
        )
        PrimaryCta(label = "Open ${held.title}", enabled = true, onClick = onOpenExisting)
    } else {
        state.nearMiss?.let { near -> NearMissLink(near, onOpenExisting) }
        val photoUri = state.capturedPhotoUri
        val tracksInsectStage = photoUri != null && state.fields.taxClass == TaxClass.INSECT
        var insectStage by rememberSaveable(tracksInsectStage, state.selectedIndex) { mutableStateOf<InsectStage?>(null) }
        if (tracksInsectStage) InsectStagePicker(insectStage, onSelect = { insectStage = it }, enabled = state.canAccept)
        var ratePhoto by rememberSaveable(photoUri, state.selectedIndex) { mutableStateOf(false) }
        if (ratePhoto && photoUri != null) {
            PhotoRatingDialog(
                photoUri = photoUri,
                onDismiss = { ratePhoto = false },
                onSave = { rating, framing ->
                    ratePhoto = false
                    onAccept(SightingMetadata(
                        insectStage = insectStage.takeIf { tracksInsectStage },
                        rating = PhotoRating.from(rating),
                        framing = framing,
                    ))
                },
            )
        }
        PrimaryCta(
            label = if (state.saving) "Saving…" else state.acceptLabel,
            enabled = state.canAccept,
            onClick = {
                if (photoUri == null) onAccept(SightingMetadata()) else ratePhoto = true
            },
            modifier = Modifier.padding(top = 6.dp),
        )
    }

    Text(
        text = if (state.handEditing) "Done editing by hand" else "Edit all details by hand",
        style = MaterialTheme.typography.labelMedium,
        color = colors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, colors.rule, RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleHandEditing)
            .padding(vertical = 12.dp),
    )

    state.fields.imageAttribution?.let { AttributionLine(it, Modifier.padding(bottom = 24.dp)) }
}

@Composable
private fun CandidateRow(
    candidate: SpeciesCandidate,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accentSoft else colors.card)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.rule,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        SilhouetteIcon(
            silhouetteRes = defaultSilhouetteFor(candidate.taxClass),
            taxClass = candidate.taxClass,
            size = 26.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = candidate.commonName ?: candidate.scientificName,
                style = MaterialTheme.typography.titleSmall,
                color = colors.fg,
            )
            Text(
                text = "${candidate.scientificName} · ${candidate.kingdom.wireName} · " +
                    candidate.taxClass.wireName,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
            )
        }
        Text(
            text = candidate.confidenceLabel,
            style = MaterialTheme.typography.labelSmall,
            color = if (candidate.isNameMatch) {
                colors.ok
            } else {
                colors.warn
            },
        )
    }
}

@Composable
private fun MiniHero(state: ConfirmSpeciesUiState.Card) {
    val colors = DexTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.silBg),
    ) {
        val url = state.fields.imageUrl
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = state.fields.commonName,
                // D30, same rule as the detail hero: this is the image the pipeline pulled
                // from Wikimedia, and cropping it to fill is how the confirmation card came
                // to show a bird's wing. The frame is the species' first impression.
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            SilhouetteIcon(
                silhouetteRes = state.fields.silhouetteRes,
                taxClass = state.fields.taxClass,
                size = 64.dp,
            )
        }
    }
    if (!state.imageFound) {
        Text(
            text = "No image found — the class silhouette stands in.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.faint,
        )
    }
}
