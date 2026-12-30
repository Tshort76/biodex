package dev.tlong.biodex.ui.nav

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import dev.tlong.biodex.data.usage.Screen
import dev.tlong.biodex.data.usage.Usage
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun UsageObserver(nav: NavHostController, usage: Usage) {
    LifecycleResumeEffect(usage) {
        usage.foreground(true)
        onPauseOrDispose { usage.foreground(false) }
    }
    LaunchedEffect(nav) {
        nav.currentBackStackEntryFlow.collectLatest { entry ->
            val screen = with(entry.destination) {
                when {
                    hasRoute<DexGrid>() -> Screen.GRID
                    hasRoute<EntryDetail>() -> Screen.DETAIL
                    hasRoute<Identify>() -> Screen.IDENTIFY
                    hasRoute<ConfirmSpecies>() -> Screen.CONFIRM
                    hasRoute<PhotoViewer>() -> Screen.VIEWER
                    hasRoute<Nearest>() -> Screen.NEAREST
                    hasRoute<Stats>() -> Screen.STATS
                    hasRoute<Settings>() -> Screen.SETTINGS
                    hasRoute<Licenses>() -> Screen.LICENSES
                    else -> return@collectLatest
                }
            }
            val start = SystemClock.elapsedRealtime()
            usage.visit(screen)
            withFrameNanos { usage.firstFrame(screen, SystemClock.elapsedRealtime() - start) }
        }
    }
}
