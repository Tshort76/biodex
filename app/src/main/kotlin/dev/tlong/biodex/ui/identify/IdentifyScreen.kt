package dev.tlong.biodex.ui.identify

import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import dev.tlong.biodex.R
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.ui.capture.PhotoRatingDialog
import dev.tlong.biodex.ui.capture.PickedPhoto
import dev.tlong.biodex.ui.capture.PlacePromptDialog
import dev.tlong.biodex.ui.capture.openInLens
import dev.tlong.biodex.ui.common.DexBackButton
import dev.tlong.biodex.ui.common.InsectStagePicker
import dev.tlong.biodex.ui.common.PrimaryCta
import dev.tlong.biodex.ui.common.SightingSexPicker
import dev.tlong.biodex.ui.common.SilhouetteIcon
import dev.tlong.biodex.ui.reveal.RAINBOW_ARC
import dev.tlong.biodex.ui.theme.DexTheme

/**
 * D78. Reached from the grid's ＋ with a photo already picked: find out what it is, then
 * capture it — or add it and capture it — without picking the photo again.
 */
@Composable
fun IdentifyRoute(
    photo: PickedPhoto,
    onBack: () -> Unit,
    onCaptured: (speciesId: String, isFirst: Boolean, personalBest: Int?) -> Unit,
    onAdd: (IdentifyEvent.Add) -> Unit,
) {
    val context = LocalContext.current
    val viewModel: IdentifyViewModel = viewModel(
        key = "identify:${photo.uri}",
        factory = IdentifyViewModel.factory(context.appContainer, photo),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val placePrompt by viewModel.workflow.prompt.collectAsStateWithLifecycle()
    val lensPrompt by viewModel.lensPrompt.collectAsStateWithLifecycle()
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    val openLens: (Boolean) -> Unit = { automatic ->
        viewModel.lens.skipAutoOpen()
        val prompt = viewModel.lensPrompt.value
        val launchedAt = System.currentTimeMillis()
        if (openInLens(context, photo.uri, prompt, allowChooser = !automatic)) {
            viewModel.lens.onLaunch(launchedAt, prompt)
            message = null
        } else {
            message = "Google Lens couldn’t open. Search by species name or try again."
        }
    }

    // Android allows clipboard reads once Identify has window focus again. Lens sends no result.
    val window = LocalWindowInfo.current
    val focused = window.isWindowFocused
    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        if (viewModel.lens.shouldAutoOpen) {
            viewModel.awaitLensPrompt()
            if (window.isWindowFocused && viewModel.lens.shouldAutoOpen) openLens(true)
        } else {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            viewModel.lens.onReturn(
                clipboardTimestamp = { clipboard?.primaryClipDescription?.timestamp },
                clipboardText = {
                    clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                },
            )?.let(viewModel::onLensName)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is IdentifyEvent.Captured -> onCaptured(event.speciesId, event.isFirst, event.personalBest)
                is IdentifyEvent.Add -> onAdd(event)
                IdentifyEvent.Unreadable -> message = "That photo could not be read — nothing was saved."
            }
        }
    }

    val leave = {
        viewModel.onLeave()
        onBack()
    }
    BackHandler(onBack = leave)

    placePrompt?.let { place ->
        PlacePromptDialog(
            place = place,
            onQueryChange = viewModel.workflow::search,
            onPlaceEntered = viewModel.workflow::submit,
            onDismiss = { viewModel.workflow.cancel(releasePhoto = false) },
        )
    }

    IdentifyScreen(
        state = state,
        message = message,
        onBack = leave,
        onOpenLens = { openLens(false) },
        placeForLens = lensPrompt != null,
        onQueryChange = viewModel::onQueryChange,
        onSearchOnline = viewModel::onSearchOnline,
        onSelect = viewModel::onSelect,
        onRegister = viewModel::onRegister,
    )
}

/**
 * D81's layout: the photo takes the top of the screen, the name goes under it, and one button
 * registers — a capture of the species the dex holds, or an add of one it does not.
 */
@Composable
fun IdentifyScreen(
    state: IdentifyUiState,
    message: String?,
    onBack: () -> Unit,
    onOpenLens: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearchOnline: () -> Unit,
    onSelect: (String) -> Unit,
    onRegister: (SightingMetadata) -> Unit,
    placeForLens: Boolean = false,
) {
    val colors = DexTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp)
            .padding(bottom = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DexBackButton(onBack = onBack)
            Text(
                text = "What is it?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.fg,
            )
        }

        // The photo gives way to everything else, so the keyboard shrinks it rather than the list.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.silBg),
        ) {
            AsyncImage(
                model = state.photo.uri,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            // D102: Lens is another app, so it wears the entry's box-and-arrow (D99).
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.card)
                    .clickable(onClick = onOpenLens)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "Google Lens",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                )
                Icon(
                    painter = painterResource(R.drawable.ic_open_in_new),
                    contentDescription = "Opens in Google Lens",
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        NameField(
            query = state.query,
            onQueryChange = onQueryChange,
            canSearchOnline = state.canSearchOnline,
            onSearchOnline = onSearchOnline,
        )
        if (state.query.isEmpty()) {
            Text(
                text = if (placeForLens) {
                    "Lens gets the place on your clipboard — paste it into Ask. Copy the name there and come back."
                } else {
                    "Copy the name in Lens and come back — it fills in here."
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.faint,
            )
        }

        onlineLine(state)?.let { OnlineRow(it) }

        if (state.results.isNotEmpty()) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(max = 168.dp),
            ) {
                items(state.results, key = { it.id }) { species ->
                    SpeciesRow(species, selected = species.id == state.target?.id, onClick = { onSelect(species.id) })
                }
            }
        }

        message?.let {
            Text(text = it, style = MaterialTheme.typography.labelSmall, color = colors.warn)
        }
        val species = state.target
        key(species?.id) {
            var sex by rememberSaveable { mutableStateOf<SightingSex?>(null) }
            var insectStage by rememberSaveable { mutableStateOf<InsectStage?>(null) }
            if (species?.taxClass == TaxClass.INSECT) {
                InsectStagePicker(insectStage, onSelect = { insectStage = it }, enabled = state.canRegister)
            }
            if (species?.tracksSex == true) {
                SightingSexPicker(sex, onSelect = { sex = it }, enabled = state.canRegister)
            }
            var ratePhoto by rememberSaveable(state.photo.uri) { mutableStateOf(false) }
            if (ratePhoto && species != null) {
                PhotoRatingDialog(
                    photoUri = state.photo.uri,
                    onDismiss = { ratePhoto = false },
                    onSave = { rating, framing ->
                        ratePhoto = false
                        onRegister(SightingMetadata(sex, insectStage, PhotoRating.from(rating), framing))
                    },
                )
            }
            PrimaryCta(
                label = state.registerLabel,
                enabled = state.canRegister,
                onClick = {
                    if (species == null) onRegister(SightingMetadata()) else ratePhoto = true
                },
                fill = if (state.unlocksSpecies) Brush.horizontalGradient(RAINBOW_ARC) else null,
            )
        }
    }
}

@Composable
private fun NameField(
    query: String,
    onQueryChange: (String) -> Unit,
    canSearchOnline: Boolean,
    onSearchOnline: () -> Unit,
) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.codeBg)
            .padding(start = 12.dp, end = 3.dp, top = 3.dp, bottom = 3.dp),
    ) {
        Box(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
            if (query.isEmpty()) {
                Text(
                    text = "Type or paste its name",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.faint,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.fg),
                cursorBrush = SolidColor(colors.accent),
                // D90: the keyboard's search key asks online, as the microscope does.
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (canSearchOnline) onSearchOnline() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // D101: the field's own icons — the microscope asks online, the x empties the field.
        if (canSearchOnline) {
            FieldIcon(R.drawable.ic_biotech, "Search online", colors.accent, onSearchOnline)
        }
        if (query.isNotEmpty()) {
            FieldIcon(R.drawable.ic_close, "Clear the name", colors.muted) { onQueryChange("") }
        }
    }
}

@Composable
private fun FieldIcon(icon: Int, description: String, tint: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** D88: what the online lookup found, with its picture so it can be held up against the photo. */
@Composable
private fun OnlineRow(line: OnlineLine) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        line.imageUrl?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                // D30: a Wikimedia picture is fitted, never cropped to fill.
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.silBg),
            )
        }
        Text(
            text = line.text,
            style = MaterialTheme.typography.labelSmall,
            color = if (line.warning) colors.warn else colors.muted,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SpeciesRow(species: SpeciesSummary, selected: Boolean, onClick: () -> Unit) {
    val colors = DexTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accentSoft else colors.card)
            .border(1.dp, if (selected) colors.accent else colors.rule, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.silBg),
        ) {
            SilhouetteIcon(
                silhouetteRes = species.silhouetteRes,
                taxClass = species.taxClass,
                size = 26.dp,
                tint = if (species.caught) colors.accent else colors.sil,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = species.commonName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            species.scientificName?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // D97: the outline says selected, so this says caught or not, selected or not.
        Text(
            text = when {
                InsectStage.LARVA in species.recordedInsectStages &&
                    InsectStage.ADULT !in species.recordedInsectStages -> "✓ Larva recorded"
                species.caught -> "✓ caught"
                else -> "uncaught"
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (species.caught) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (species.caught) colors.accent else colors.faint,
        )
    }
}
