package dev.tlong.biodex.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.PhotoReference
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.ui.theme.BioDexTheme

private fun previewDetail(caught: Boolean) = SpeciesDetail(
    summary = SpeciesSummary(
        id = "western-screech-owl",
        regionId = "pacific",
        dexNumber = 21,
        source = SpeciesSource.CURATED,
        detailsPending = false,
        commonName = "Western Screech-Owl",
        scientificName = "Megascops kennicottii",
        taxClass = TaxClass.BIRD,
        kingdom = Kingdom.ANIMAL,
        silhouetteRes = "sil_bird",
        ecosystemIds = listOf("oak-chaparral", "riparian-wetland", "urban-suburban"),
        caughtAt = if (caught) 1_756_512_000_000L else null,
        thumbPath = null,
        captureCount = if (caught) 2 else 0,
    ),
    habitatText = "Low-elevation woodlands, streamside groves and suburban parks; roosts by " +
        "day in tree cavities. Listen for a soft bouncing-ball trill at dusk.",
    description = null,
    imageUrl = "https://upload.wikimedia.org/example.jpg",
    infoUrl = "https://en.wikipedia.org/wiki/Western_screech_owl",
    imageAttribution = "Wikimedia · CC BY-SA",
    userEditedFields = emptyList(),
)

@Preview(name = "Entry detail — caught, with photo strip", widthDp = 380, heightDp = 900)
@Composable
private fun EntryDetailCaughtPreview() {
    BioDexTheme {
        EntryDetailScreen(
            state = EntryDetailUiState(
                detail = previewDetail(caught = true),
                ecosystemNames = listOf("Oak Woodland & Chaparral", "Riparian & Wetland"),
                captures = listOf(
                    Capture(
                        id = "cap-1",
                        speciesId = "western-screech-owl",
                        photo = PhotoReference("content://media/external/images/1", "thumbnails/cap-1.jpg"),
                        takenAt = 1_788_118_920_000L,
                        createdAt = 1_788_118_920_000L,
                    ),
                ),
                caughtCount = 47,
                totalCount = 120,
                loading = false,
            ),
            filesDir = "/data/user/0/dev.tlong.biodex/files",
            onBack = {},
            onCapture = {},
            onOpenPhoto = {},
            onOpenNearest = {},
        )
    }
}

@Preview(name = "Entry detail — uncaught", widthDp = 380, heightDp = 780)
@Composable
private fun EntryDetailUncaughtPreview() {
    BioDexTheme {
        EntryDetailScreen(
            state = EntryDetailUiState(
                detail = previewDetail(caught = false),
                ecosystemNames = listOf("Oak Woodland & Chaparral"),
                caughtCount = 46,
                totalCount = 120,
                loading = false,
            ),
            filesDir = "/data/user/0/dev.tlong.biodex/files",
            onBack = {},
            onCapture = {},
            onOpenPhoto = {},
            onOpenNearest = {},
        )
    }
}
