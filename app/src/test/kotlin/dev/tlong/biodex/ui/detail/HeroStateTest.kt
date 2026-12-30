package dev.tlong.biodex.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class HeroStateTest {
    @Test fun referenceOpensOnlyAnExternalPhotoOrEncodedImageSearch() {
        val url = "https://upload.wikimedia.org/owl.jpg"
        assertEquals(url, referencePhotosUrl(url, null, "Owl"))
        assertEquals(
            "https://www.google.com/search?q=Tyto+alba&tbm=isch",
            referencePhotosUrl("file:///private", "Tyto alba", "Owl"),
        )
        assertEquals(
            "https://www.google.com/search?q=A+%26+B&tbm=isch",
            referencePhotosUrl(null, null, "A & B"),
        )
    }
}
