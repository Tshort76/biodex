package dev.tlong.biodex.data.usage

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class UsageCountersTest {
    private var now = 0L
    private val counters = UsageCounters { now }

    @Test fun screenTimeExcludesBackgroundAndCountsOneVisitAcrossResume() {
        counters.foreground(true)
        counters.visit(Screen.GRID)
        now = 25
        counters.foreground(false)
        now = 500
        counters.foreground(true)
        counters.visit(Screen.GRID)
        now = 535
        counters.visit(Screen.DETAIL)
        assertEquals(60L, counters.report.totalMs["foreground.GRID"])
        assertEquals(1L, counters.report.counts["visit.GRID"])
        assertEquals(1L, counters.report.counts["path.GRID.DETAIL"])
    }

    @Test fun successfulCaptureIsNotAlsoAbandonedOnReturn() {
        counters.visit(Screen.IDENTIFY)
        counters.record(Action.CAPTURE_STARTED)
        now = 1200
        counters.record(Action.CAPTURE_SAVED)
        counters.visit(Screen.GRID)
        assertEquals(1200L, counters.report.totalMs["CAPTURE_SAVED"])
        assertFalse("CAPTURE_ABANDONED" in counters.report.counts)
    }

    @Test fun cancelledAndReplacedPhotosAreCountedOnceEach() {
        counters.visit(Screen.DETAIL)
        counters.record(Action.CAPTURE_STARTED)
        counters.record(Action.CAPTURE_STARTED)
        counters.record(Action.CAPTURE_ABANDONED)
        counters.visit(Screen.GRID)
        assertEquals(2L, counters.report.counts["CAPTURE_ABANDONED"])
    }

    @Test fun resetClearsInFlightCaptureAndStaysOffAcrossReload() {
        counters.record(Action.CAPTURE_STARTED)
        counters.reset(false)
        counters.record(Action.SEARCH)
        counters.visit(Screen.DETAIL)
        val restored = Json.decodeFromString<UsageReport>(Json.encodeToString(counters.report))
        assertEquals(UsageReport(enabled = false), restored)
        counters.reset(true)
        counters.record(Action.CAPTURE_SAVED)
        assertEquals(UsageReport(), counters.report)
    }
}
