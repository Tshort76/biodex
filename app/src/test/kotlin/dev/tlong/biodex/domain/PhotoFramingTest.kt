package dev.tlong.biodex.domain

import org.junit.Assert.*
import org.junit.Test

class PhotoFramingTest {
    @Test fun subjectGetsMarginAndScalesWithSource() {
        val frame = PhotoFraming.suggest(1000, 500, .4f, .4f, .6f, .6f)
        assertEquals(PhotoFraming.Crop(365, 115, 270, 270), frame.crop(1000, 500))
        assertEquals(PhotoFraming.Crop(73, 23, 54, 54), frame.crop(200, 100))
        assertEquals(frame, PhotoFraming.decode(frame.encode()))
    }

    @Test fun panAndZoomStayInBoundsAndReset() {
        val frame = PhotoFraming.Original.move(500, 1000, 20f, 5f, -4f)
        assertEquals(PhotoFraming.Crop(0, 875, 125, 125), frame.crop(500, 1000))
        assertEquals(PhotoFraming.Original, frame.move(500, 1000, .01f, 0f, 0f))
        assertEquals(PhotoFraming.Original, PhotoFraming.suggest(500, 1000, 0f, 0f, 1f, 1f))
    }

    @Test fun corruptOrUnzoomedValuesUseTheOriginal() {
        listOf(null, "", "NaN,0,3", "1,1,9", "-1,0,3", "0,0,1").forEach {
            assertNull(PhotoFraming.decode(it))
        }
    }
}
