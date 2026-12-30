package dev.tlong.biodex.ui.capture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.data.usage.Action

/** Invoke once on a persisted capture, before navigating or showing the reveal. */
@Composable
fun rememberCaptureFeedback(): () -> Unit {
    val usage = LocalContext.current.appContainer.usage
    val haptics = LocalHapticFeedback.current
    return remember(usage, haptics) {
        {
            usage.record(Action.CAPTURE_SAVED)
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }
}
