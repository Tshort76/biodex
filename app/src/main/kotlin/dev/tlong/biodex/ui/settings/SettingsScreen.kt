package dev.tlong.biodex.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tlong.biodex.R
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.photo.GrantPressure
import dev.tlong.biodex.ui.common.DexBackBar
import dev.tlong.biodex.ui.common.SectionHeader
import dev.tlong.biodex.ui.common.USES_DISCLAIMER
import dev.tlong.biodex.ui.theme.DexTheme

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
    val context = LocalContext.current
    val container = context.appContainer
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // S01's other half. `OpenDocument` rather than `GetContent`: the user is picking a file
    // they already have, and this is the picker that shows Downloads and Drive.
    val archivePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.import(uri.toString())
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShareArchive ->
                    context.startActivity(archiveChooserFor(event.uri, event.fileName))
            }
        }
    }

    SettingsScreen(
        state = state,
        onBack = onBack,
        onAutoOpenLens = viewModel::setAutoOpenLens,
        onKeepLocalCopy = viewModel::setKeepLocalCopy,
        onExport = viewModel::export,
        onImport = { archivePicker.launch(ARCHIVE_MIME_TYPES) },
        onClearCaches = viewModel::clearReferenceCaches,
        onOpenLicenses = onOpenLicenses,
    )
}

@Composable
internal fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DexTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.fg,
            )
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = confirmLabel, color = colors.stop, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel", color = colors.muted)
            }
        },
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onAutoOpenLens: (Boolean) -> Unit,
    onKeepLocalCopy: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onClearCaches: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
    val colors = DexTheme.colors
    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        ConfirmDialog(
            title = "Clear the cached pictures?",
            body = clearCacheConfirmBody(state.cacheSizes),
            confirmLabel = "Clear",
            onConfirm = {
                confirmClear = false
                onClearCaches()
            },
            onDismiss = { confirmClear = false },
        )
    }

    Scaffold(containerColor = colors.bg) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DexBackBar(onBack = onBack, title = "Settings")

            if (state.message != null) {
                MessageCard(text = state.message, warning = state.messageIsWarning)
            }

            SectionHeader("Photos")
            SettingCard {
                SettingSwitch(
                    title = "Automatically open Google Lens",
                    description = "Send photos shared to BioDex straight to Lens. Copy the species name there and come back.",
                    checked = state.autoOpenLens,
                    onChange = onAutoOpenLens,
                )
            }
            SettingCard {
                SettingSwitch(
                    title = "Also keep full-size originals",
                    description = "BioDex saves an offline image up to 1,280 px for each new photo. " +
                        "Turn this on to also store the original for export. Existing sightings stay unchanged.",
                    checked = state.keepLocalCopy,
                    onChange = onKeepLocalCopy,
                )
                Text(
                    text = grantLine(state.grantCount, state.grantPressure),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.grantPressure == GrantPressure.FINE) {
                        colors.faint
                    } else {
                        colors.warn
                    },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            SettingHeader(
                "Backup",
                "Export saves your collection, thumbnails and available full-size photos in a ZIP file. " +
                    "The export summary lists any missing photos.\n\n" +
                    "Import adds missing items, keeps existing records and stores restored photos in BioDex.",
            )
            SettingCard {
                PrimaryButton(
                    label = when (state.busy) {
                        SettingsBusy.EXPORTING -> "Exporting…"
                        else -> "Export collection…"
                    },
                    enabled = state.busy == null,
                    onClick = onExport,
                )
                Box(modifier = Modifier.height(6.dp))
                SecondaryButton(
                    label = when (state.busy) {
                        SettingsBusy.IMPORTING -> "Importing…"
                        else -> "Import from an archive…"
                    },
                    enabled = state.busy == null,
                    onClick = onImport,
                )
            }

            SettingHeader(
                "Caches",
                "Clearing cached pictures and lookups frees space. Field sketches, photos and sightings " +
                    "stay on this device. Future lookups need a connection.",
            )
            SettingCard {
                Text(
                    text = cacheLine(state.cacheSizes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fg,
                )
                Box(modifier = Modifier.height(10.dp))
                SecondaryButton(
                    label = when (state.busy) {
                        SettingsBusy.CLEARING -> "Clearing…"
                        else -> "Clear reference caches"
                    },
                    enabled = state.busy == null,
                    // D49: the ask, not the act. This button is inside a scrolling page and a
                    // mis-tap threw away every picture on the phone — cheap to refetch, but
                    // slow and silent, and indistinguishable from the app breaking.
                    onClick = { confirmClear = true },
                )
            }

            RatingSettings()
            UsageSettings()

            SettingHeader(
                "About",
                "BioDex 1.0 tracks sightings in the Pacific USA and Argentina. Species information and " +
                    "images come from Wikipedia and Wikimedia Commons. Names come from GBIF.",
            )
            SettingCard {
                // M30: the same sentence the uses section carries, repeated where a user
                // looks for what the app claims.
                Text(
                    text = USES_DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
                Box(modifier = Modifier.height(8.dp))
                TextButton(onClick = onOpenLicenses) {
                    Text(text = "Licenses and attribution ›", color = colors.accent)
                }
            }

            Box(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun SettingCard(content: @Composable () -> Unit) {
    val colors = DexTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .border(1.dp, colors.rule, RoundedCornerShape(12.dp))
            .padding(14.dp),
    ) {
        content()
    }
}

@Composable
private fun MessageCard(text: String, warning: Boolean) {
    val colors = DexTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (warning) colors.warn else colors.ok,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (warning) colors.warnSoft else colors.accentSoft)
            .padding(12.dp),
    )
}

/** `.cta` — the accent-filled button. */
@Composable
private fun PrimaryButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = DexTheme.colors
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        color = if (enabled) colors.card else colors.faint,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) colors.accent else colors.rule)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp, horizontal = 14.dp),
    )
}

/** `.cta.ghost` — outlined. */
@Composable
internal fun SecondaryButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = DexTheme.colors
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = if (enabled) colors.accent else colors.faint,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, if (enabled) colors.accent else colors.rule, RoundedCornerShape(10.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp, horizontal = 14.dp),
    )
}

@Composable
internal fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val colors = DexTheme.colors
    Row(
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.fg,
        )
        SettingInfo(title, description)
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedThumbColor = colors.card, checkedTrackColor = colors.accent),
        )
    }
}

@Composable
private fun SettingHeader(title: String, description: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionHeader(title, Modifier.padding(bottom = 8.dp))
        SettingInfo(title, description)
    }
}

@Composable
private fun SettingInfo(title: String, description: String) {
    var open by remember { mutableStateOf(false) }
    val colors = DexTheme.colors
    IconButton(onClick = { open = true }) {
        Icon(
            painterResource(R.drawable.ic_setting_info),
            contentDescription = "More about $title",
            tint = colors.muted,
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = colors.card,
            title = { Text(title, color = colors.fg) },
            text = { Text(description, Modifier.verticalScroll(rememberScrollState()), color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("Close", color = colors.accent) }
            },
        )
    }
}
