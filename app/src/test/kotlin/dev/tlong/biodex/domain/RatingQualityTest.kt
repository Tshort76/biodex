package dev.tlong.biodex.domain

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingQualityTest {
    private fun score(pixel: (Int, Int) -> Int) = suggestPhotoRating(
        ByteArray(200 * 160) { pixel(it % 200, it / 200).toByte() }, 200, 160,
    ).halfStars

    @Test fun crispModerateCropCanEarnThreeStars() {
        val pixels = ByteArray(32 * 32) { if (it % 32 < 16) 55 else 195.toByte() }
        assertEquals(6, suggestPhotoRating(pixels, 32, 32).halfStars)
    }

    @Test fun noiseAndSharpBackgroundDoNotEarnTopStars() {
        val random = Random(42)
        assertTrue(score { _, _ -> 96 + random.nextInt(65) } <= 2)
        val soft = score { x, y ->
            if (y < 16) {
                if (x % 4 < 2) 55 else 195
            } else 55 + (x - 97).coerceIn(0, 7) * 20
        }
        assertTrue(soft <= 3)
        assertEquals(6, score { x, _ -> if (x < 100) 55 else 195 })
        assertEquals(6, score { x, y -> if (x < y) 55 else 195 })
    }

    @Test fun personalizationWarmsUpAndRespectsCaps() {
        val raw = PhotoRatingSuggestion(4, "Good")
        var model = RatingCalibration()
        repeat(5) { model = model.learn(4, 6) }
        assertEquals(raw, model.adjust(raw))
        model = model.learn(4, 6)
        assertEquals(5, model.adjust(raw).halfStars)
        assertEquals(2, model.adjust(PhotoRatingSuggestion(2, "Soft", 2)).halfStars)
        repeat(100) { model = model.learn(4, 1) }
        assertEquals(3, model.adjust(raw).halfStars)
        assertEquals(1, model.adjust(PhotoRatingSuggestion(1, "Clipped", 1)).halfStars)
    }
}
