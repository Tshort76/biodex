package dev.tlong.biodex.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoZoomTest {
    @Test fun resetDisallowsPanAndDoubleZoomReachesEachEdge() {
        assertEquals(0f, panLimit(400, 1f), 0f)
        assertEquals(200f, panLimit(400, 2f), 0f)
    }
}
