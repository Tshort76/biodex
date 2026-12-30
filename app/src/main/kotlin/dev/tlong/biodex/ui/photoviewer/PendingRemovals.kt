package dev.tlong.biodex.ui.photoviewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import dev.tlong.biodex.AppContainer
import dev.tlong.biodex.data.usage.Action
import dev.tlong.biodex.ui.theme.DexTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class Removal(val message: String, val undo: Action) {
    DELETE("Deleting sighting", Action.UNDO_DELETE),
    UNLINK("Unlinking photo", Action.UNDO_UNLINK),
}

// D114: queue separate undo windows. Only the visible request's timer runs.
internal class RemovalRequest(val id: String, val action: Removal)

internal class PendingRemovals : ViewModel() {
    private var queue by mutableStateOf(emptyList<RemovalRequest>())
    val current get() = queue.firstOrNull()
    private val writes = Mutex()
    private val committing = mutableSetOf<String>()

    fun enqueue(id: String, action: Removal) {
        if (id !in committing && queue.none { it.id == id }) queue = queue + RemovalRequest(id, action)
    }

    fun undo(request: RemovalRequest, record: (Action) -> Unit) {
        if (request !in queue) return
        queue = queue - request
        record(request.action.undo)
    }

    fun open(id: String, record: (Action) -> Unit, navigate: () -> Unit) {
        if (id in committing) return
        queue.find { it.id == id }?.let { undo(it, record) }
        navigate()
    }

    fun expire(request: RemovalRequest, container: AppContainer) {
        if (current !== request) return
        committing.add(request.id)
        queue = queue.drop(1)
        viewModelScope.launch {
            try {
                writes.withLock {
                    when (request.action) {
                        Removal.DELETE -> container.captureRegistrar.deleteCapture(request.id)
                        Removal.UNLINK -> container.captureRegistrar.unlinkPhoto(request.id)
                    }
                }
            } finally {
                committing.remove(request.id)
            }
        }
    }
}

@Composable
internal fun RemovalNotice(removals: PendingRemovals, container: AppContainer) {
    val request = removals.current ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(request, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(5_000)
            removals.expire(request, container)
        }
    }
    Box(
        Modifier.fillMaxSize().navigationBarsPadding().imePadding()
            .padding(horizontal = 12.dp, vertical = 84.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Snackbar(
            action = {
                TextButton(onClick = { removals.undo(request) { container.usage.record(it) } }) {
                    Text("Undo", color = DexTheme.colors.accent)
                }
            },
            containerColor = DexTheme.colors.card,
            contentColor = DexTheme.colors.fg,
        ) { Text(request.action.message) }
    }
}
