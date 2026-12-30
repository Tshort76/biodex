package dev.tlong.biodex.data.settings

import android.util.AtomicFile
import androidx.core.util.writeText
import dev.tlong.biodex.domain.RatingCalibration
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Device-only, independent of usage reports. Only the aggregate survives the dialog. */
internal class RatingPreferences(directory: File, scope: CoroutineScope) {
    private val file = AtomicFile(File(directory, "rating-calibration"))
    private val writes = Channel<String>(Channel.CONFLATED)
    var enabled = true
        private set
    var calibration = RatingCalibration()
        private set

    init {
        val saved = runCatching { file.readFully().decodeToString() }.getOrNull()
        enabled = saved != "off"
        if (enabled && saved != null) {
            val count = saved.substringBefore(',').toIntOrNull()
            val mean = saved.substringAfter(',').toFloatOrNull()
            if (count != null && count in 1..20 && mean != null && mean in -2f..2f) {
                calibration = RatingCalibration(count, mean)
            }
        }
        scope.launch {
            for (snapshot in writes) {
                try {
                    file.writeText(snapshot)
                } catch (_: IOException) {
                    // A failed preference write must never prevent a sighting.
                }
            }
        }
    }

    fun reset(enable: Boolean) {
        enabled = enable
        calibration = RatingCalibration()
        writes.trySend(if (enable) "0,0" else "off")
    }

    fun learn(raw: Int, chosen: Int) {
        if (!enabled) return
        calibration = calibration.learn(raw, chosen)
        writes.trySend("${calibration.samples},${calibration.bias}")
    }
}
