package dev.tlong.biodex.ui.grid

import dev.tlong.biodex.data.catalogue.RealCatalogueAsset
import dev.tlong.biodex.domain.DexProgress
import dev.tlong.biodex.domain.Meter
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.domain.USER_DEX_NUMBER_BASE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The grid's search and filter composition (M14). Nothing here touches Room, Android or a
 * ViewModel: `dexGridUiState` is the same function the ViewModel wraps, and the "repository"
 * is three MutableStateFlows — which is what makes M14 checkable with no phone attached.
 */
class DexGridStateTest {

    // ---- the fake catalogue: 120 curated species plus one user-added ----------------

    private fun species(
        n: Int,
        name: String,
        taxClass: TaxClass,
        ecosystems: List<String>,
        caught: Boolean = false,
        scientific: String? = null,
        source: SpeciesSource = SpeciesSource.CURATED,
    ) = SpeciesSummary(
        id = "sp-$n",
        regionId = "pacific",
        dexNumber = n,
        source = source,
        detailsPending = false,
        commonName = name,
        scientificName = scientific,
        taxClass = taxClass,
        kingdom = taxClass.kingdom,
        silhouetteRes = "sil_" + taxClass.wireName,
        ecosystemIds = ecosystems,
        caughtAt = if (caught) 1_756_512_000_000L else null,
        thumbPath = null,
        captureCount = if (caught) 1 else 0,
    )

    @Test fun showcaseFitsCompleteRowsWithoutReorderingOrDroppingResults() {
        val rows = (1..35).map { n ->
            species(n, "Bird ${36 - n}", TaxClass.BIRD, emptyList(), caught = true).copy(
                coverAspect = when (n % 3) { 0 -> null; 1 -> 1.6f; else -> 0.7f },
                coverShiny = n % 7 == 0, coverRatingHalfStars = n % 7,
                bestRatingHalfStars = n % 7, caughtAt = n.toLong(),
            )
        }
        DexSort.entries.forEach { sort ->
            val ordered = filterSpecies(rows, "", DexGridFilters(), sort)
            for (size in 0..ordered.size) {
                val spans = showcaseSpans(ordered.take(size))
                assertEquals(size, spans.size)
                var index = 0
                while (index < size) {
                    val width = spans[index]
                    assertTrue(width in listOf(2, 3, 6))
                    repeat(6 / width) { assertEquals(width, spans[index++]) }
                }
                assertEquals(size, index)
            }
        }
    }

    @Test fun showcaseFavorsTheDisplayedPhotoOverOtherSightings() {
        val sketch = species(1, "Owl", TaxClass.BIRD, emptyList())
        val portrait = sketch.copy(coverAspect = .8f, bestRatingHalfStars = 6, shinyCount = 1)
        val landscape = sketch.copy(coverAspect = 1.6f)
        fun firstWidth(first: SpeciesSummary, third: SpeciesSummary) =
            showcaseSpans(listOf(first, sketch, third, sketch, sketch)).first()
        assertEquals(3, firstWidth(portrait, landscape))
        assertEquals(6, firstWidth(landscape, portrait))
        assertEquals(6, firstWidth(portrait.copy(coverRatingHalfStars = 6), landscape))
        assertEquals(6, firstWidth(portrait.copy(coverShiny = true), landscape.copy(coverRatingHalfStars = 6)))
        assertEquals(listOf(3, 3, 3, 3), showcaseSpans(List(4) { sketch }).toList())
    }

    @Test fun collectionNarrowsClassesAndKeepsCompatibleSelections() {
        val bird = species(1, "Owl", TaxClass.BIRD, emptyList())
        val cactus = species(2, "Cholla", TaxClass.CACTUS, emptyList(), caught = true)
        val mushroom = species(3, "Morel", TaxClass.MUSHROOM, emptyList())
        val rows = listOf(bird, cactus, mushroom)
        val animals = DexGridFilters(collection = CollectionFilter.ANIMALS)
        val others = animals.copy(taxClass = TaxClass.BIRD).withCollection(CollectionFilter.NON_ANIMALS)
        assertEquals(listOf(bird), filterSpecies(rows, "", animals))
        assertEquals(listOf(cactus, mushroom), filterSpecies(rows, "", others))
        assertEquals(listOf(cactus), filterSpecies(rows, "", others.copy(caught = CaughtFilter.CAUGHT)))
        assertTrue(classChips(others).all { it.kingdom != bird.kingdom })
        assertFalse(others.isEmpty)
        assertEquals(others, others.afterCapture(TaxClass.CACTUS))
        assertTrue(others.afterCapture(TaxClass.BIRD).isEmpty)
        val onlyCacti = others.copy(taxClass = TaxClass.CACTUS).withCollection(CollectionFilter.ALL)
        assertEquals(listOf(cactus), filterSpecies(rows, "", onlyCacti))
    }

    private val named = listOf(
        species(3, "Great Blue Heron", TaxClass.BIRD, listOf("riparian-wetland")),
        species(
            21,
            "Western Screech-Owl",
            TaxClass.BIRD,
            listOf("oak-chaparral", "riparian-wetland"),
            caught = true,
            scientific = "Megascops kennicottii",
        ),
        species(
            66,
            "Western Fence Lizard",
            TaxClass.REPTILE,
            listOf("oak-chaparral"),
            scientific = "Sceloporus occidentalis",
        ),
        species(67, "Western Tanager", TaxClass.BIRD, listOf("alpine")),
        species(88, "Banana Slug", TaxClass.OTHER_INVERTEBRATE, listOf("coastal-rainforest")),
        species(90, "American Beaver", TaxClass.MAMMAL, listOf("riparian-wetland"), scientific = "Castor canadensis"),
        species(91, "Snow Leopard", TaxClass.MAMMAL, listOf("alpine"), caught = true),
    )

    /** 120 curated species; the five named ones sit at their own dex numbers. */
    private val catalogue: List<SpeciesSummary> = buildList {
        val taken = named.associateBy { it.dexNumber }
        for (n in 1..120) {
            add(taken[n] ?: species(n, "Filler Species $n", TaxClass.MAMMAL, listOf("alpine")))
        }
    }

    private val userAdded = species(
        USER_DEX_NUMBER_BASE + 1,
        "Varied Thrush",
        TaxClass.BIRD,
        listOf("coastal-rainforest"),
        source = SpeciesSource.USER,
    )

    private val progress = DexProgress(
        regionId = "pacific",
        regionName = "Pacific USA",
        animals = Meter(caught = 1, total = 120, userAdded = 1),
        perClass = emptyList(),
        perEcosystem = emptyList(),
    )

    // ---- the composition under test ------------------------------------------------

    private val speciesFlow = MutableStateFlow(catalogue + userAdded)
    private val query = MutableStateFlow("")
    private val filters = MutableStateFlow(DexGridFilters())
    private val sort = MutableStateFlow(DexSort.DEX_NUMBER)

    private fun state(): DexGridUiState = runBlocking {
        dexGridUiState(
            species = speciesFlow,
            progress = MutableStateFlow(progress),
            query = query,
            filters = filters,
            sort = sort,
        ).first()
    }

    private fun names(): List<String> = state().species.map { it.commonName }

    // ---- D69: what the header's ＋ does with the search ----------------------------------

    @Test
    fun shinyFilterUsesSightingsRegardlessOfRating() {
        val owl = species(1, "Owl", TaxClass.BIRD, emptyList(), caught = true)
        val shiny = owl.copy(shinyCount = 2)
        val filters = DexGridFilters(shinyOnly = true)
        assertFalse(filters.isEmpty)
        assertFalse(matchesFilters(owl.copy(bestRatingHalfStars = 6), filters))
        assertTrue(matchesFilters(shiny, filters))
        assertFalse(matchesFilters(shiny, filters.copy(taxClass = TaxClass.FISH)))
        assertTrue(filters.afterCapture(TaxClass.BIRD).isEmpty)
        assertEquals(filters, filters.afterCapture(TaxClass.BIRD, hasShiny = true))
    }

    @Test
    fun ratingSortUsesBestPhotoThenNameAndKeepsUnratedSpeciesLast() {
        val owl = species(1, "Owl", TaxClass.BIRD, emptyList(), caught = true)
        val rows = listOf(
            owl, owl.copy(commonName = "Jay", bestRatingHalfStars = 3),
            owl.copy(commonName = "Wren", bestRatingHalfStars = 6),
            owl.copy(commonName = "crow", bestRatingHalfStars = 6),
            species(4, "Dove", TaxClass.BIRD, emptyList()),
        )
        fun names(filters: DexGridFilters) =
            filterSpecies(rows, "", filters, DexSort.RATING).map { it.commonName }
        assertEquals(listOf("crow", "Wren", "Jay", "Dove", "Owl"), names(DexGridFilters()))
        assertEquals(listOf("Dove"), names(DexGridFilters(CaughtFilter.UNCAUGHT)))
        assertTrue(names(DexGridFilters(taxClass = TaxClass.FISH)).isEmpty())
    }

    @Test
    fun `an empty search leaves ＋ to open Register`() {
        assertEquals(null, state().addableName)
        query.value = "   "
        assertEquals(null, state().addableName)
    }

    @Test
    fun `a name the dex holds, by common or scientific name, opens Register not an add`() {
        query.value = "heron"
        assertEquals(null, state().addableName)
        query.value = "Megascops"
        assertEquals(null, state().addableName)
        query.value = "varied thrush"
        assertEquals("the user's own species count as held", null, state().addableName)
        query.value = "varied thrush bird"
        assertEquals("a held name leading a longer query is held (D88)", null, state().addableName)
    }

    @Test
    fun `a name the dex does not hold is offered to ＋, trimmed`() {
        query.value = "  Pacific Wren "
        assertEquals("Pacific Wren", state().addableName)
        query.value = "northern varied thrush"
        assertEquals("a word before a held name names another species (D93)", "northern varied thrush", state().addableName)
    }

    @Test
    fun `a misspelled name is addable and does not show a near match`() {
        query.value = "Western Tanagre"
        assertTrue(names().isEmpty())
        assertEquals("Western Tanagre", state().addableName)
    }

    @Test
    fun `orca is addable, and the beaver is not shown for it (D82)`() {
        query.value = "orca"
        assertEquals("orca", state().addableName)
        assertFalse(names().contains("American Beaver"))
    }

    @Test
    fun `a filter that hides the held species does not make its name addable`() {
        query.value = "heron"
        filters.value = DexGridFilters(caught = CaughtFilter.CAUGHT)
        assertEquals(null, state().addableName)
    }

    // ---- search --------------------------------------------------------------------

    @Test
    fun `heron search returns only herons in each shipped catalogue`() {
        val expected = mapOf(
            "pacific" to setOf("Great Blue Heron", "Green Heron", "Black-crowned Night Heron"),
            "argentina" to setOf("Cocoi Heron", "Black-crowned Night Heron", "Whistling Heron"),
        )
        expected.forEach { (region, herons) ->
            val species = RealCatalogueAsset.documentFor("catalogue/$region.json").species.map {
                species(
                    it.dexNumber, it.commonName, TaxClass.fromWireName(it.taxClass), it.ecosystemIds,
                    scientific = it.scientificName,
                )
            }
            assertEquals(
                region, herons,
                filterSpecies(species, "heron", DexGridFilters()).map { it.commonName }.toSet(),
            )
        }
    }

    @Test
    fun `search narrows to name matches and is case-insensitive`() {
        query.value = "western"
        assertEquals(
            listOf("Western Screech-Owl", "Western Fence Lizard", "Western Tanager"),
            names(),
        )
        query.value = "WESTERN"
        assertEquals(3, names().size)
    }

    @Test
    fun `search also matches the scientific name`() {
        query.value = "sceloporus"
        assertEquals(listOf("Western Fence Lizard"), names())
    }

    @Test
    fun `search ignores hyphens but requires the typed letters in a name`() {
        query.value = "westrn"
        assertTrue(names().isEmpty())
        query.value = "screechowl"
        assertEquals(listOf("Western Screech-Owl"), names())
        query.value = "kenicottii"
        assertTrue(names().isEmpty())
        query.value = "kennicottii"
        assertEquals(listOf("Western Screech-Owl"), names())
    }

    @Test
    fun `search folds accents and punctuation without matching a shorter name in the query`() {
        speciesFlow.value = listOf(species(1, "Garcéta Azul", TaxClass.BIRD, emptyList()))
        query.value = "GARCETA-AZUL"
        assertEquals(listOf("Garcéta Azul"), names())
        query.value = "Garceta Azul bird"
        assertTrue(names().isEmpty())
    }

    @Test
    fun `clearing the search restores the whole catalogue`() {
        query.value = "western"
        assertEquals(3, state().species.size)
        query.value = ""
        assertEquals(121, state().species.size)
    }

    // ---- filters -------------------------------------------------------------------

    @Test
    fun `class and catch status compose`() {
        filters.value = DexGridFilters(taxClass = TaxClass.BIRD, caught = CaughtFilter.CAUGHT)
        assertEquals(listOf("Western Screech-Owl"), names())
    }

    @Test
    fun `search composes with both chips`() {
        query.value = "western"
        filters.value = DexGridFilters(taxClass = TaxClass.REPTILE)
        assertEquals(listOf("Western Fence Lizard"), names())

        filters.value = DexGridFilters(taxClass = TaxClass.REPTILE, caught = CaughtFilter.CAUGHT)
        assertTrue(names().isEmpty())
    }

    @Test
    fun `caught filter splits the catalogue and composes with search`() {
        filters.value = DexGridFilters(caught = CaughtFilter.CAUGHT)
        assertEquals(listOf("Western Screech-Owl", "Snow Leopard"), names())

        filters.value = DexGridFilters(caught = CaughtFilter.UNCAUGHT)
        assertEquals(119, state().species.size)
        assertFalse(names().contains("Western Screech-Owl"))

        query.value = "western"
        assertEquals(listOf("Western Fence Lizard", "Western Tanager"), names())
    }

    @Test
    fun `clearing every filter restores the whole catalogue`() {
        filters.value = DexGridFilters(
            caught = CaughtFilter.CAUGHT,
            taxClass = TaxClass.REPTILE,
        )
        assertTrue(state().species.isEmpty())
        filters.value = DexGridFilters()
        assertEquals(121, state().species.size)
        assertTrue(state().filters.isEmpty)
    }

    // ---- ordering and the header ---------------------------------------------------

    @Test
    fun `grid stays in dex order with user-added species trailing`() {
        val numbers = state().species.map { it.dexNumber }
        assertEquals(numbers.sorted(), numbers)
        assertEquals(userAdded.commonName, names().last())
    }

    @Test
    fun `name order is alphabetical and case-insensitive`() {
        // The user types the name on a species they add, and types it however they like:
        // "oak titmouse" is a real row in the shipped dex. A default String sort would file
        // every lower-case name after every upper-case one, which is not alphabetical to a
        // reader looking for the letter O.
        speciesFlow.value = listOf(
            species(3, "Zebra Finch", TaxClass.BIRD, emptyList()),
            species(1, "acorn woodpecker", TaxClass.BIRD, emptyList()),
            species(2, "Bald Eagle", TaxClass.BIRD, emptyList()),
        )
        sort.value = DexSort.NAME

        assertEquals(listOf("acorn woodpecker", "Bald Eagle", "Zebra Finch"), names())
    }

    @Test
    fun `name order breaks ties on the dex number, so the grid never reshuffles`() {
        speciesFlow.value = listOf(
            species(9, "Dipper", TaxClass.BIRD, emptyList()),
            species(4, "Dipper", TaxClass.BIRD, emptyList()),
        )
        sort.value = DexSort.NAME

        assertEquals(listOf(4, 9), state().species.map { it.dexNumber })
    }

    @Test
    fun `first sighting order starts with the newest first catch and puts uncaught species last`() {
        speciesFlow.value = listOf(
            species(1, "Uncaught Bird", TaxClass.BIRD, emptyList()),
            species(9, "Same Day Bird", TaxClass.BIRD, emptyList()).copy(caughtAt = 300, captureCount = 1),
            species(2, "Often Seen Bird", TaxClass.BIRD, emptyList()).copy(caughtAt = 100, captureCount = 5),
            species(5, "New Bird", TaxClass.BIRD, emptyList()).copy(caughtAt = 300, captureCount = 1),
        )
        sort.value = DexSort.FIRST_SIGHTING

        assertEquals(listOf(5, 9, 2, 1), state().species.map { it.dexNumber })

        filters.value = DexGridFilters(caught = CaughtFilter.CAUGHT)
        assertEquals(listOf(5, 9, 2), state().species.map { it.dexNumber })
    }

    @Test
    fun `the saved order is read back, and anything unrecognised opens in the default (D47)`() {
        for (sort in DexSort.entries) {
            assertEquals(sort, dexSortFromWireName(sort.wireName))
        }
        assertEquals(DexSort.NAME, dexSortFromWireName("NAME"))
        assertEquals(DexSort.DEFAULT, dexSortFromWireName(null))
        assertEquals(DexSort.DEFAULT, dexSortFromWireName(""))
        assertEquals(DexSort.DEFAULT, dexSortFromWireName("by_colour"))
    }

    @Test
    fun `the grid opens in name order (D42)`() {
        assertEquals(DexSort.NAME, DexSort.DEFAULT)
        assertEquals(DexSort.NAME, DexGridUiState().sort)
        val opened = runBlocking {
            dexGridUiState(
                species = speciesFlow,
                progress = MutableStateFlow(progress),
                query = query,
                filters = filters,
            ).first()
        }
        assertEquals(DexSort.NAME, opened.sort)
        assertEquals(opened.species.map { it.commonName }.sortedBy { it.lowercase() }, opened.species.map { it.commonName })
    }

    @Test
    fun `sort survives clearing the filters, because it is not one`() {
        sort.value = DexSort.NAME
        filters.value = DexGridFilters(caught = CaughtFilter.CAUGHT)
        filters.value = DexGridFilters()

        val s = state()
        assertTrue(s.filters.isEmpty)
        assertEquals(DexSort.NAME, s.sort)
        assertEquals(names().sortedBy { it.lowercase() }, names())
    }

    @Test
    fun `header reads the region`() {
        val s = state()
        // The name comes from the `regions` table now, not from title-casing the id (11.1).
        assertEquals("Pacific USA", s.regionLabel)
        assertFalse(s.loading)
    }

    @Test
    fun `class picker offers only available classes and a selected class from the prior region`() {
        val selected = DexGridFilters(taxClass = TaxClass.REPTILE)
        assertEquals(setOf(TaxClass.REPTILE, TaxClass.BIRD), classChips(selected, setOf(TaxClass.BIRD)).toSet())
        assertEquals(listOf(TaxClass.BIRD), classChips(DexGridFilters(), setOf(TaxClass.BIRD)))
    }

    @Test
    fun `an empty database reads as loading, not as an empty catalogue`() {
        speciesFlow.value = emptyList()
        assertTrue(
            runBlocking {
                dexGridUiState(
                    species = speciesFlow,
                    progress = MutableStateFlow(DexProgress.Empty),
                    query = query,
                    filters = filters,
                ).first()
            }.loading,
        )
    }

    @Test
    fun `a search matching nothing is an empty result, not a loading state`() {
        query.value = "no such animal"
        val s = state()
        assertTrue(s.species.isEmpty())
        assertFalse(s.loading)
        assertTrue(s.isFiltered)
    }
}
