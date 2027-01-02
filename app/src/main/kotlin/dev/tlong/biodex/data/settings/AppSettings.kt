package dev.tlong.biodex.data.settings

import android.content.Context
import dev.tlong.biodex.data.repo.ALL_REGIONS_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * S03 and anything else that is a handful of booleans (ARCHITECTURE.md 4.5: plain
 * `SharedPreferences`, deliberately not DataStore).
 *
 * [keepLocalCopyNow] is what `AppContainer` hands `CaptureRegistrar`, and it reads the
 * preference on every call rather than closing over a value — a registration that happens
 * after the user flips the switch must see the new setting, not the one that was true when
 * the container was built.
 *
 * **No API key lives anywhere any more** (D59). The Pl@ntNet key did live here, and nowhere
 * else, from v6 to v20 (M39, D24), for the reason that still stands: this repository is
 * public, and a build-time key is one careless `git add` from being published. The old
 * preference is removed by name on first construction below, never read.
 */
class AppSettings(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val tracking = MutableStateFlow(
        prefs.getStringSet("dimorphic", null).orEmpty().associateWith { true } +
            prefs.getStringSet("dimorphicOff", null).orEmpty().associateWith { false },
    )
    val sexTrackingOverrides = tracking.asStateFlow()

    fun trackSex(id: String, enabled: Boolean) {
        val overrides = tracking.value + (id to enabled)
        prefs.edit()
            .putStringSet("dimorphic", overrides.filterValues { it }.keys)
            .putStringSet("dimorphicOff", overrides.filterValues { !it }.keys)
            .apply()
        tracking.value = overrides
    }

    /** D127. Applies only to incoming image shares. */
    fun autoOpenLensNow(): Boolean = prefs.getBoolean(KEY_AUTO_OPEN_LENS, true)

    fun setAutoOpenLens(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_OPEN_LENS, enabled).apply()
    }

    private val _keepLocalCopy = MutableStateFlow(keepLocalCopyNow())

    /** For the Settings screen's switch. */
    val keepLocalCopy: StateFlow<Boolean> = _keepLocalCopy.asStateFlow()

    fun keepLocalCopyNow(): Boolean = prefs.getBoolean(KEY_KEEP_LOCAL_COPY, false)

    fun setKeepLocalCopy(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_LOCAL_COPY, enabled).apply()
        _keepLocalCopy.value = enabled
    }

    /**
     * D59. Pl@ntNet identification is gone, and so is its key. The four preferences it kept
     * are removed by name on first construction — the key was a secret the user pasted in,
     * and a secret with no reader left has no business surviving in `shared_prefs`. Never
     * read, never logged: `remove` is the only call.
     */
    private fun forgetIdentificationPrefs() {
        prefs.edit()
            .remove(RETIRED_KEY_PLANTNET)
            .remove(RETIRED_KEY_IDENTIFICATION_MONTH)
            .remove(RETIRED_KEY_IDENTIFICATION_USED)
            .remove(RETIRED_KEY_IDENTIFICATION_CAP)
            .apply()
    }

    init {
        forgetIdentificationPrefs()
    }

    // -----------------------------------------------------------------------
    // The grid's order (D47). Stored as the sort's wire name; this class deliberately does
    // not know the enum, which lives with the screen that uses it.
    // -----------------------------------------------------------------------

    private val _showcase = MutableStateFlow(prefs.getBoolean(KEY_SHOWCASE, true))
    val showcase = _showcase.asStateFlow()

    fun setShowcase(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOWCASE, enabled).apply()
        _showcase.value = enabled
    }

    private val _dexSort = MutableStateFlow(prefs.getString(KEY_DEX_SORT, null))
    val dexSort: StateFlow<String?> = _dexSort.asStateFlow()

    fun setDexSort(wireName: String) {
        prefs.edit().putString(KEY_DEX_SORT, wireName).apply()
        _dexSort.value = wireName
    }

    // -----------------------------------------------------------------------
    // The regional dex on screen (D94). Every screen reads the region through the repository,
    // which follows this flow, so a switch on the grid reaches Stats, Identify and the add
    // card without any of them knowing there is more than one region.
    // -----------------------------------------------------------------------

    private val _activeRegion = MutableStateFlow(prefs.getString(KEY_ACTIVE_REGION, null) ?: ALL_REGIONS_ID)

    val activeRegion: StateFlow<String> = _activeRegion.asStateFlow()

    fun setActiveRegion(regionId: String) {
        prefs.edit().putString(KEY_ACTIVE_REGION, regionId).apply()
        _activeRegion.value = regionId
    }

    companion object {
        const val PREFS_NAME = "settings"
        private const val KEY_AUTO_OPEN_LENS = "auto_open_lens"

        /** D94: absent until the user first switches region; all regions are visible. */
        const val KEY_ACTIVE_REGION = "active_region"

        /** D47: absent until the user picks an order; the grid's own default stands in. */
        const val KEY_SHOWCASE = "dex_showcase"
        const val KEY_DEX_SORT = "dex_sort"

        /** Default off: linking, not storing, is the point (DESIGN.md D6/S03). */
        const val KEY_KEEP_LOCAL_COPY = "keep_local_copy"

        // v6–v20's identification preferences, kept only so they can be removed (D59).
        private const val RETIRED_KEY_PLANTNET = "plantnet_api_key"
        private const val RETIRED_KEY_IDENTIFICATION_MONTH = "identification_month"
        private const val RETIRED_KEY_IDENTIFICATION_USED = "identification_used"
        private const val RETIRED_KEY_IDENTIFICATION_CAP = "identification_cap"
    }
}
