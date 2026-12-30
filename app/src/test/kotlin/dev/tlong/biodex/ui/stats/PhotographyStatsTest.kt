package dev.tlong.biodex.ui.stats

import dev.tlong.biodex.domain.RatedPhoto
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotographyStatsTest {
    @Test fun countsPhotosButDeduplicatesRecordsAndHonorsRegion() {
        val stats = photographyStats(setOf("owl", "heron"), listOf(
            RatedPhoto("owl", 3), RatedPhoto("owl", 5), RatedPhoto("owl", 6),
            RatedPhoto("heron", 6), RatedPhoto("heron", 6), RatedPhoto("other", 6),
        ))
        assertEquals(listOf(0, 0, 1, 0, 1, 3), stats.counts)
        assertEquals(2, stats.threeStarSpecies)
        assertEquals(1, stats.improvedSpecies)
    }
}
