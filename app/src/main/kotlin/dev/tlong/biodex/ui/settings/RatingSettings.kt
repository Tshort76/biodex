package dev.tlong.biodex.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.tlong.biodex.appContainer
import dev.tlong.biodex.ui.common.SectionHeader

@Composable
internal fun RatingSettings() {
    val preferences = LocalContext.current.appContainer.ratingPreferences
    var enabled by remember { mutableStateOf(preferences.enabled) }
    var learned by remember { mutableStateOf(preferences.calibration.samples > 0) }
    SectionHeader("Photo ratings")
    SettingCard {
        SettingSwitch(
            title = "Personalize suggestions",
            description = "After six ratings, BioDex can adjust suggestions by half a star. " +
                "Turning this off clears the adjustment on this device. Saved stars stay the same.",
            checked = enabled,
        ) {
            preferences.reset(it)
            enabled = it
            learned = false
        }
        if (enabled && learned) SecondaryButton("Reset personalization", true) {
            preferences.reset(true)
            learned = false
        }
    }
}
