package dev.tlong.biodex.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoRatingTest {
    @Test
    fun `crisp subject edges earn a higher suggestion than blurred edges`() {
        val width = 200
        val height = 160
        val crisp = ByteArray(width * height) { i -> if (i % width < 100) 55 else 195.toByte() }
        val blurred = ByteArray(width * height) { i ->
            (55 + (i % width - 97).coerceIn(0, 7) * 20).toByte()
        }

        val sharpRating = suggestPhotoRating(crisp, width, height)
        val softRating = suggestPhotoRating(blurred, width, height)
        assertTrue(sharpRating.halfStars > softRating.halfStars)
    }

    @Test
    fun `a completely clipped subject gets the minimum rating`() {
        assertEquals(1, suggestPhotoRating(ByteArray(200 * 160), 200, 160).halfStars)
    }

    @Test
    fun `a tiny crop cannot get a high automatic suggestion`() {
        val thumbnail = ByteArray(12 * 12) { i -> if (i % 12 < 6) 55 else 195.toByte() }
        assertTrue(suggestPhotoRating(thumbnail, 12, 12).halfStars <= 3)
    }
}
