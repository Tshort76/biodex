package dev.tlong.biodex.ui.identify

import androidx.lifecycle.SavedStateHandle

/** D127. One automatic launch per shared photo, with one clipboard read on return. */
internal class LensHandoff(
    private val state: SavedStateHandle,
    sharedPhoto: Boolean,
    autoOpenEnabled: Boolean,
) {
    private val autoOpen = sharedPhoto && autoOpenEnabled

    val shouldAutoOpen: Boolean
        get() = autoOpen && state.get<Boolean>(AUTO_OPEN_HANDLED) != true

    fun skipAutoOpen() {
        state[AUTO_OPEN_HANDLED] = true
    }

    fun onLaunch(launchedAt: Long, prompt: String?) {
        state[LAUNCHED_AT] = launchedAt
        state[PROMPT] = prompt
    }

    fun onReturn(clipboardTimestamp: () -> Long?, clipboardText: () -> String?): String? {
        val launchedAt = state.remove<Long>(LAUNCHED_AT) ?: return null
        val prompt = state.remove<String>(PROMPT)
        val copiedAt = clipboardTimestamp() ?: return null
        // Android records copy time, so copying the same name again still counts as new.
        if (copiedAt <= launchedAt) return null
        return nameFromClipboard(clipboardText()?.takeUnless { it == prompt })
    }

    private companion object {
        const val AUTO_OPEN_HANDLED = "lensAutoOpenHandled"
        const val LAUNCHED_AT = "lensLaunchedAt"
        const val PROMPT = "lensPrompt"
    }
}
