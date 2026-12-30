package dev.tlong.biodex.ui.detail

import dev.tlong.biodex.ui.common.photoZoom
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.ui.theme.DexTheme

/** Only compose a network request when the owner asks to see the photograph. */
@Composable
internal fun ReferencePhotoDialog(detail: SpeciesDetail, url: String, onDismiss: () -> Unit) {
    val summary = detail.summary
    val browser = LocalUriHandler.current
    val colors = DexTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = colors.bg) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(summary.commonName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                        color = colors.fg)
                    TextButton(onClick = onDismiss) { Text("Done", color = colors.accent) }
                }
                Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                    var loading by remember(url) { mutableStateOf(true) }
                    var failed by remember(url) { mutableStateOf(false) }
                    AsyncImage(
                        model = url,
                        contentDescription = "Reference photo of ${summary.commonName}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().photoZoom(url),
                        onSuccess = { loading = false },
                        onError = { loading = false; failed = true },
                    )
                    if (loading) CircularProgressIndicator(color = colors.accent)
                    if (failed) Text("Couldn’t load the reference photo.", color = colors.muted)
                }
                detail.imageAttribution?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted,
                        modifier = Modifier.padding(top = 8.dp))
                }
                ExternalLink("Open in browser") { browser.openUri(url) }
            }
        }
    }
}
