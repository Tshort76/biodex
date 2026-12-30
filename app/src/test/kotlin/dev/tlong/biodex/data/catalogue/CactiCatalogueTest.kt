package dev.tlong.biodex.data.catalogue

import dev.tlong.biodex.domain.CACTUS_DEX_NUMBER_BASE
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.TaxClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CactiCatalogueTest {
    @Test fun eachRegionImportsNumberedCactiWithRangeAndLineage() {
        for (path in CATALOGUE_ASSET_PATHS) {
            val document = RealCatalogueAsset.documentFor(path)
            val cacti = document.species.filter { it.kingdom == "cacti" }
            assertTrue(path, cacti.isNotEmpty())
            cacti.forEachIndexed { index, row ->
                val entity = row.toEntity(document.regionId)
                assertEquals(Kingdom.CACTI, entity.kingdom)
                assertEquals(TaxClass.CACTUS, entity.taxClass)
                assertEquals(CACTUS_DEX_NUMBER_BASE + index + 1, entity.dexNumber)
                assertEquals("Cactaceae", row.lineage?.family)
                assertTrue(row.id, row.rangeCells.isNotEmpty())
            }
        }
    }
}
