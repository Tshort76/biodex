package dev.tlong.biodex.ui.detail

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.usage.Action

/** Keep the selected entry alive across rotation and trips to the viewer, without
 * retaining a ViewModel (and its photos and map) for every species ever visited. */
internal class DetailStores : ViewModel() {
    private val stores = mutableMapOf<String, ViewModelStore>()

    fun owner(id: String) = object : ViewModelStoreOwner {
        override val viewModelStore = stores.getOrPut(id) { ViewModelStore() }
    }

    fun retain(ids: Collection<String>) {
        (stores.keys - ids.toSet()).forEach { stores.remove(it)?.clear() }
    }

    override fun onCleared() = retain(emptyList())
}

@Composable
internal fun SpeciesPager(
    order: List<String>,
    initialIndex: Int,
    onBack: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onOpenNearest: (String) -> Unit,
    onBackfillReady: (String) -> Unit,
    onCaptured: (String, String?) -> Unit,
) {
    val pager = rememberPagerState(initialPage = initialIndex) { order.size }
    val stores: DetailStores = viewModel()
    val usage = LocalContext.current.appContainer.usage
    var previous by remember { mutableStateOf(pager.settledPage) }
    var locked by remember { mutableStateOf(false) }
    LaunchedEffect(pager.settledPage) {
        val page = pager.settledPage
        if (page != previous) usage.record(Action.SWIPE)
        previous = page
        stores.retain(order.subList(maxOf(0, page - 1), minOf(order.size, page + 2)))
    }
    HorizontalPager(
        state = pager,
        key = { order[it] },
        beyondViewportPageCount = 1,
        userScrollEnabled = !locked,
    ) { page ->
        val id = order[page]
        val owner = remember(id) { stores.owner(id) }
        EntryDetailRoute(
            speciesId = id,
            justUnlocked = false,
            owner = owner,
            active = page == pager.settledPage,
            onLock = { locked = it },
            onBack = onBack,
            onOpenPhoto = onOpenPhoto,
            onOpenNearest = { onOpenNearest(id) },
            onBackfillReady = onBackfillReady,
            onCaptured = { onCaptured(id, it) },
        )
    }
}
