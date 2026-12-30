package dev.tlong.biodex.data.catalogue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SketchCoverageTest {
    @Test fun everyBundledSpeciesHasOneLocalColorPlate() {
        val ids = CATALOGUE_ASSET_PATHS.flatMap { path ->
            RealCatalogueAsset.documentFor(path).species.map { it.id }
        }.toSet()
        val dir = RealCatalogueAsset.path.resolveSibling("../sketches").normalize()
        val files = dir.listFiles().orEmpty().filter { it.extension == "webp" }
        assertEquals(ids, files.map { it.nameWithoutExtension }.filterNot {
            it.startsWith("taxon-") || it.startsWith("user-")
        }.toSet())
        files.forEach { file ->
            val header = file.inputStream().use { it.readNBytes(12) }
            assertTrue(file.name, header.size == 12 && String(header, 8, 4) == "WEBP")
        }
    }
}
