package dev.tlong.biodex.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.ui.common.SectionHeader
import dev.tlong.biodex.ui.theme.DexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun UsageSettings() {
    val context = LocalContext.current
    val usage = context.appContainer.usage
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(usage.enabled) }
    var disable by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val snapshot = usage.export()
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use {
                            it.write(snapshot.encodeToByteArray())
                        }
                    }.isSuccess
                }
                message = if (saved) "Usage report saved." else "Couldn’t save the report. Try another folder."
            }
        }
    }
    SectionHeader("Usage")
    SettingCard {
        SettingSwitch(
            title = "Keep local usage totals",
            description = "Screen visits, actions and timings stay on this device until you export them. " +
                "Totals exclude photos, places and search text.",
            checked = enabled,
        ) {
            if (it) {
                usage.reset(true)
                enabled = true
            } else disable = true
        }
        if (enabled) {
            Box(Modifier.height(10.dp))
            SecondaryButton("Export usage report", true) { export.launch("biodex-usage.json") }
            message?.let {
                Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall,
                    color = DexTheme.colors.fg)
            }
        }
    }
    if (disable) ConfirmDialog(
        title = "Turn off usage totals?",
        body = "This clears the totals on this device. Previously exported reports stay where you saved them.",
        confirmLabel = "Turn off and clear",
        onConfirm = {
            usage.reset(false)
            enabled = false
            message = null
            disable = false
        },
        onDismiss = { disable = false },
    )
}
