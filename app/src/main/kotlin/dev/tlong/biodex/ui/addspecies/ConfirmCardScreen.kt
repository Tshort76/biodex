package dev.tlong.biodex.ui.addspecies

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.net.MatchKind
import dev.tlong.biodex.data.net.SpeciesCandidate
import dev.tlong.biodex.domain.Ecosystem
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.SpeciesFields
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.ui.common.DexBackButton
import dev.tlong.biodex.ui.common.PrimaryCta
import dev.tlong.biodex.ui.theme.BioDexTheme
import dev.tlong.biodex.ui.theme.DexTheme

@Composable
fun ConfirmSpeciesRoute(
    draftId: String,
    onBack: () -> Unit,
    /** D69: added, not caught yet. */
    onNotCaught: (speciesId: String) -> Unit,
    /** D69: added and caught — to its entry, where the photo is registered. */
    onCaught: (speciesId: String) -> Unit,
    /** D78: added and captured with the Identify screen's photo; the route plays the reveal. */
    onAddedAndCaptured: (speciesId: String) -> Unit = onCaught,
    onUpdated: (speciesId: String) -> Unit,
) {
    val container = LocalContext.current.appContainer
    val viewModel: ConfirmSpeciesViewModel = viewModel(
        key = draftId,
        factory = ConfirmSpeciesViewModel.factory(container, draftId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is ConfirmSpeciesViewModel.Event.NotCaught -> onNotCaught(event.speciesId)
                is ConfirmSpeciesViewModel.Event.Caught -> onCaught(event.speciesId)
                // The same move as "Yes": open that species' entry, with the grid behind it.
                is ConfirmSpeciesViewModel.Event.OpenExisting -> onCaught(event.speciesId)
                is ConfirmSpeciesViewModel.Event.AddedAndCaptured -> onAddedAndCaptured(event.speciesId)
                is ConfirmSpeciesViewModel.Event.Updated -> onUpdated(event.speciesId)
                ConfirmSpeciesViewModel.Event.Dismissed -> onBack()
            }
        }
    }

    ConfirmSpeciesScreen(
        state = state,
        onBack = onBack,
        onSelectCandidate = viewModel::onSelectCandidate,
        onToggleAlternatives = viewModel::onToggleAlternatives,
        onToggleEcosystem = viewModel::onToggleEcosystem,
        onToggleHandEditing = viewModel::onToggleHandEditing,
        onEditField = viewModel::onEditField,
        onToggleKingdom = viewModel::onToggleKingdom,
        onSelectTaxClass = viewModel::onSelectTaxClass,
        onAccept = viewModel::onAccept,
        onNotCaught = viewModel::onNotCaught,
        onCaught = viewModel::onCaught,
        onOpenExisting = viewModel::onOpenExisting,
    )
}

@Composable
fun ConfirmSpeciesScreen(
    state: ConfirmSpeciesUiState,
    onBack: () -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onToggleAlternatives: () -> Unit,
    onToggleEcosystem: (String) -> Unit,
    onToggleHandEditing: () -> Unit,
    onEditField: (String, (SpeciesFields) -> SpeciesFields) -> Unit,
    onToggleKingdom: () -> Unit,
    onSelectTaxClass: (TaxClass) -> Unit,
    onAccept: (SightingMetadata) -> Unit,
    onNotCaught: () -> Unit = {},
    onCaught: () -> Unit = {},
    onOpenExisting: () -> Unit = {},
) {
    val colors = DexTheme.colors
    // D69. Once the species is written, Back means "not yet" — never a return to a card that
    // would add it a second time.
    BackHandler(enabled = state is ConfirmSpeciesUiState.Added, onBack = onNotCaught)
    Scaffold(containerColor = colors.bg) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DexBackButton(onBack = if (state is ConfirmSpeciesUiState.Added) onNotCaught else onBack)
                Text(
                    text = if ((state as? ConfirmSpeciesUiState.Card)?.isBackfill == true) {
                        "Fill In the Details"
                    } else {
                        "Add a Species"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.fg,
                )
            }

            when (state) {
                ConfirmSpeciesUiState.Loading -> Text(
                    text = "Looking this one up…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )

                ConfirmSpeciesUiState.Missing -> Text(
                    text = "This draft is gone — the app restarted before it was saved. " +
                        "Search the name again to start over.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )

                is ConfirmSpeciesUiState.Added -> AddedBody(
                    state = state,
                    onNotCaught = onNotCaught,
                    onCaught = onCaught,
                )

                is ConfirmSpeciesUiState.Card -> CardBody(
                    state = state,
                    onSelectCandidate = onSelectCandidate,
                    onToggleAlternatives = onToggleAlternatives,
                    onToggleEcosystem = onToggleEcosystem,
                    onToggleHandEditing = onToggleHandEditing,
                    onEditField = onEditField,
                    onToggleKingdom = onToggleKingdom,
                    onSelectTaxClass = onSelectTaxClass,
                    onAccept = onAccept,
                    onOpenExisting = onOpenExisting,
                )
            }
        }
    }
}

/**
 * D69's question. The species already exists, so both answers are navigation: the photo that
 * proves a catch is registered from the entry, the same way as for any catalogue species.
 */
@Composable
private fun AddedBody(
    state: ConfirmSpeciesUiState.Added,
    onNotCaught: () -> Unit,
    onCaught: () -> Unit,
) {
    val colors = DexTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(top = 24.dp),
    ) {
        Text(
            text = "${state.title} is in your dex.",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.fg,
        )
        Text(
            text = "Have you caught it?",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.fg,
            modifier = Modifier.padding(top = 8.dp),
        )
        PrimaryCta(label = "Yes — register my photo", enabled = true, onClick = onCaught)
        Text(
            text = "Not yet",
            style = MaterialTheme.typography.labelLarge,
            color = colors.muted,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, colors.rule, RoundedCornerShape(12.dp))
                .clickable(onClick = onNotCaught)
                .padding(vertical = 14.dp),
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(name = "Confirm card — populated", showBackground = true)
@Composable
private fun PreviewConfirmCard() {
    BioDexTheme {
        ConfirmSpeciesScreen(
            state = previewCard(),
            onBack = {},
            onSelectCandidate = {},
            onToggleAlternatives = {},
            onToggleEcosystem = {},
            onToggleHandEditing = {},
            onEditField = { _, _ -> },
            onToggleKingdom = {},
            onSelectTaxClass = {},
            onAccept = {},
        )
    }
}

private fun previewCard() = ConfirmSpeciesUiState.Card(
    typedName = "Varied Thrush",
    isBackfill = false,
    candidates = listOf(
        SpeciesCandidate(
            scientificName = "Ixoreus naevius",
            commonName = "Varied Thrush",
            taxClass = TaxClass.BIRD,
            confidence = 100,
            matchKind = MatchKind.VERNACULAR_EXACT,
        ),
    ),
    selectedIndex = 0,
    showAlternatives = false,
    fields = SpeciesFields(
        commonName = "Varied Thrush",
        scientificName = "Ixoreus naevius",
        taxClass = TaxClass.BIRD,
        habitatText = "Breeds in dense, moist coniferous forest along the Pacific coast.",
    ),
    editedFields = emptySet(),
    habitatSource = "wikipedia:section:Distribution and habitat",
    lookupFailed = false,
    noMatch = false,
    ecosystems = listOf(
        Ecosystem("coastal-rainforest", "pacific", "Coastal Rainforest", 1),
        Ecosystem("urban-suburban", "pacific", "Urban & Suburban", 7),
    ),
    selectedEcosystemIds = setOf("coastal-rainforest"),
    dexNumber = 1004,
    handEditing = false,
    saving = false,
)
