package dev.tlong.biodex.data.usage

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class Screen { GRID, DETAIL, IDENTIFY, CONFIRM, VIEWER, NEAREST, STATS, SETTINGS, LICENSES }

enum class Action {
    SEARCH, CLASS_FILTER, STATUS_FILTER, SORT, REGION, SWIPE,
    CAPTURE_STARTED, CAPTURE_SAVED, CAPTURE_ABANDONED,
    RATING_ADJUSTED, RATING_ACCEPTED, IMAGE_ERROR, UNDO_DELETE, UNDO_UNLINK,
}

@Serializable
data class UsageReport(
    val enabled: Boolean = true,
    val counts: Map<String, Long> = emptyMap(),
    val totalMs: Map<String, Long> = emptyMap(),
)

/** Only fixed labels reach disk. No routes, arguments, identifiers or individual events. */
class UsageCounters(
    var report: UsageReport = UsageReport(),
    private val clock: () -> Long,
) {
    private var screen: Screen? = null
    private var resumedAt: Long? = null
    private var captureAt: Long? = null

    fun reset(enabled: Boolean) {
        report = UsageReport(enabled)
        captureAt = null
        resumedAt = if (enabled && resumedAt != null) clock() else null
    }

    private fun count(key: String, duration: Long? = null) {
        if (!report.enabled) return
        report = report.copy(
            counts = report.counts + (key to (report.counts.getOrDefault(key, 0L) + 1)),
            totalMs = if (duration == null) report.totalMs else
                report.totalMs + (key to (report.totalMs.getOrDefault(key, 0L) + duration)),
        )
    }

    fun record(action: Action) {
        if (!report.enabled) return
        when (action) {
            Action.CAPTURE_STARTED -> {
                if (captureAt != null) record(Action.CAPTURE_ABANDONED)
                captureAt = clock()
            }
            Action.CAPTURE_SAVED, Action.CAPTURE_ABANDONED -> {
                val start = captureAt ?: return
                captureAt = null
                count(action.name, clock() - start)
                return
            }
            else -> Unit
        }
        count(action.name)
    }

    fun visit(next: Screen) {
        if (next == screen) return
        if (next == Screen.GRID) record(Action.CAPTURE_ABANDONED)
        val now = clock()
        val previous = screen
        if (previous != null) {
            resumedAt?.let { count("foreground.$previous", now - it) }
            count("path.$previous.$next")
        }
        if (resumedAt != null) resumedAt = now
        screen = next
        count("visit.$next")
    }

    fun foreground(active: Boolean) {
        if (active == (resumedAt != null)) return
        val now = clock()
        resumedAt?.let { if (screen != null) count("foreground.$screen", now - it) }
        resumedAt = if (active) now else null
    }

    fun firstFrame(screen: Screen, elapsedMs: Long) = count("nextFrame.$screen", elapsedMs)
}

/** Single main-thread producer. Coalesce bursts of image errors into one atomic IO write. */
class Usage(directory: File, scope: CoroutineScope) {
    private val file = AtomicFile(File(directory, "usage.json"))
    private val json = Json { encodeDefaults = true; prettyPrint = true }
    private val counters = UsageCounters(
        runCatching { json.decodeFromString<UsageReport>(file.readFully().decodeToString()) }
            .getOrDefault(UsageReport()),
        android.os.SystemClock::elapsedRealtime,
    )
    private val writes = Channel<UsageReport>(Channel.CONFLATED)
    val enabled get() = counters.report.enabled

    init {
        scope.launch {
            for (snapshot in writes) {
                try {
                    val stream = file.startWrite()
                    try {
                        stream.write(json.encodeToString(snapshot).encodeToByteArray())
                        file.finishWrite(stream)
                    } catch (error: IOException) {
                        file.failWrite(stream)
                    }
                } catch (_: IOException) {
                    // Low storage must never block a capture.
                }
            }
        }
    }

    private inline fun update(change: UsageCounters.() -> Unit) {
        val before = counters.report
        counters.change()
        if (before !== counters.report) writes.trySend(counters.report)
    }

    fun record(action: Action) = update { record(action) }
    fun visit(screen: Screen) = update { visit(screen) }
    fun foreground(active: Boolean) = update { foreground(active) }
    fun firstFrame(screen: Screen, elapsedMs: Long) = update { firstFrame(screen, elapsedMs) }
    fun reset(enabled: Boolean) = update { reset(enabled) }
    fun export() = json.encodeToString(counters.report)
}
