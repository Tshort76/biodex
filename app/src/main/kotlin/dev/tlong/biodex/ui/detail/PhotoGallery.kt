package dev.tlong.biodex.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.ui.common.photoZoom
import dev.tlong.biodex.ui.photoviewer.gallerySources

internal fun openGooglePhotos(context: Context, uri: String) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(Uri.parse(uri), "image/*")
        .setPackage("com.google.android.apps.photos")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Google Photos is unavailable", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, "Relink this photo to open the original", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun PhotoGallery(startId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val photos by remember(context) { context.appContainer.dexRepository.photos() }
        .collectAsStateWithLifecycle(initialValue = null)
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding(), contentAlignment = Alignment.Center) {
            val items = photos.orEmpty()
            if (items.isEmpty()) {
                Text(if (photos == null) "Loading…" else "No photos", color = Color.White)
            } else {
                val pager = rememberPagerState(initialPage = items.indexOfFirst { it.id == startId }.coerceAtLeast(0)) {
                    items.size
                }
                HorizontalPager(state = pager, key = { items[it].id }) { page ->
                    val capture = items[page]
                    val sources = remember(capture.photo) { gallerySources(capture, context.filesDir) }
                    var index by remember(sources) { mutableIntStateOf(0) }
                    val source = sources.getOrNull(index)
                    if (source == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Photo unavailable", color = Color.White)
                        }
                    } else {
                        AsyncImage(
                            model = source,
                            contentDescription = "Photo ${page + 1} of ${items.size}",
                            modifier = Modifier.fillMaxSize().photoZoom(source),
                            onError = { index++ },
                        )
                    }
                }
            }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd)) {
                Text("Done", color = Color.White)
            }
        }
    }
}
