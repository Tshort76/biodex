package dev.tlong.biodex.ui.grid

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.ui.theme.BioDexTheme

internal fun previewSpecies(
    id: String,
    number: Int,
    name: String,
    taxClass: TaxClass,
    caught: Boolean = false,
    ecosystems: List<String> = listOf("oak-chaparral"),
) = SpeciesSummary(
    id = id,
    regionId = "pacific",
    dexNumber = number,
    source = SpeciesSource.CURATED,
    detailsPending = false,
    commonName = name,
    scientificName = "Genus species",
    taxClass = taxClass,
    kingdom = taxClass.kingdom,
    silhouetteRes = "sil_" + taxClass.wireName,
    ecosystemIds = ecosystems,
    caughtAt = if (caught) 1_756_512_000_000L else null,
    thumbPath = null,
    captureCount = if (caught) 1 else 0,
)

@Preview(name = "Dex grid", widthDp = 380, heightDp = 780)
@Composable
private fun DexGridPreview() {
    BioDexTheme {
        DexGridScreen(
            state = DexGridUiState(
                regionLabel = "Pacific USA",
                species = listOf(
                    previewSpecies("heron", 3, "Great Blue Heron", TaxClass.BIRD, caught = true),
                    previewSpecies("hum", 8, "Anna's Hummingbird", TaxClass.BIRD, caught = true),
                    previewSpecies("jay", 14, "Steller's Jay", TaxClass.BIRD, caught = true),
                    previewSpecies("deer", 41, "Black-tailed Deer", TaxClass.MAMMAL),
                    previewSpecies("coyote", 49, "Coyote", TaxClass.MAMMAL),
                    previewSpecies("lizard", 66, "Western Fence Lizard", TaxClass.REPTILE),
                    previewSpecies("frog", 77, "Pacific Tree Frog", TaxClass.AMPHIBIAN),
                    previewSpecies("slug", 88, "Banana Slug", TaxClass.OTHER_INVERTEBRATE),
                    previewSpecies("monarch", 101, "Monarch Butterfly", TaxClass.INSECT),
                ),
                loading = false,
            ),
            onQueryChange = {},
            onFilters = {},
            onSort = {},
            onOpenSpecies = {},
            onAddPhoto = {},
            onOpenStats = {},
            onOpenSettings = {},
        )
    }
}

/** Kept so the search field's "typed" state is visible in a preview too. */
@Preview(name = "Dex grid — searching", widthDp = 380, heightDp = 780)
@Composable
private fun DexGridSearchPreview() {
    BioDexTheme {
        DexGridScreen(
            state = DexGridUiState(
                regionLabel = "Pacific USA",
                query = "western",
                filters = DexGridFilters(taxClass = TaxClass.REPTILE),
                species = listOf(
                    previewSpecies("lizard", 66, "Western Fence Lizard", TaxClass.REPTILE),
                ),
                loading = false,
            ),
            onQueryChange = {},
            onFilters = {},
            onSort = {},
            onOpenSpecies = {},
            onAddPhoto = {},
            onOpenStats = {},
            onOpenSettings = {},
        )
    }
}
