package dev.tlong.biodex.ui.grid

import dev.tlong.biodex.domain.DexProgress
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.aliases
import dev.tlong.biodex.domain.SearchMatch
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.domain.TaxClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

enum class CaughtFilter(val label: String) {
    ALL("All"), CAUGHT("Caught"), UNCAUGHT("Uncaught"),
}

/** D47: changing or clearing a filter keeps the saved sort order. */
enum class DexSort(val wireName: String) {
    DEX_NUMBER("dex_number"), NAME("name"), FIRST_SIGHTING("first_sighting"), RATING("rating");

    companion object {
        /** The order a phone that has never been told otherwise opens in (D42). */
        val DEFAULT: DexSort = NAME
    }
}

/**
 * D47: the stored preference read back. Anything unrecognised — nothing saved yet, or a value
 * written by a version that named the orders differently — is [DexSort.DEFAULT], because a
 * grid that will not open is a worse answer than a grid in the wrong order.
 */
fun dexSortFromWireName(value: String?): DexSort =
    DexSort.entries.firstOrNull { it.wireName == value?.trim()?.lowercase() } ?: DexSort.DEFAULT

fun DexSort.label(): String = when (this) {
    DexSort.DEX_NUMBER -> "Dex number"
    DexSort.NAME -> "Name (A–Z)"
    DexSort.FIRST_SIGHTING -> "First sighting"
    DexSort.RATING -> "Rating"
}

enum class CollectionFilter(val label: String) {
    ALL("All"), ANIMALS("Animals"), NON_ANIMALS("Non-animals");

    fun includes(kingdom: Kingdom): Boolean = when (this) {
        ALL -> true
        ANIMALS -> kingdom == Kingdom.ANIMAL
        NON_ANIMALS -> kingdom != Kingdom.ANIMAL
    }
}

data class DexGridFilters(
    val caught: CaughtFilter = CaughtFilter.ALL,
    val taxClass: TaxClass? = null,
    val shinyOnly: Boolean = false,
    val collection: CollectionFilter = CollectionFilter.ALL,
) {
    fun withCollection(value: CollectionFilter) = copy(
        collection = value,
        taxClass = taxClass?.takeIf { value.includes(it.kingdom) },
    )

    fun afterCapture(capturedClass: TaxClass, hasShiny: Boolean = false) = copy(
        collection = if (collection.includes(capturedClass.kingdom)) collection else CollectionFilter.ALL,
        shinyOnly = shinyOnly && hasShiny,
        caught = if (caught == CaughtFilter.UNCAUGHT) CaughtFilter.ALL else caught,
        taxClass = taxClass?.takeIf { it == capturedClass },
    )

    val isEmpty: Boolean get() = collection == CollectionFilter.ALL &&
        !shinyOnly && caught == CaughtFilter.ALL && taxClass == null
}

data class DexGridUiState(
    /** The region's own name, read from the `regions` table — "Pacific USA" (11.1). */
    val regionLabel: String = "",
    val query: String = "",
    val filters: DexGridFilters = DexGridFilters(),
    val species: List<SpeciesSummary> = emptyList(),
    /** D32. Separate from [filters] because clearing the filters must not reorder the grid. */
    val sort: DexSort = DexSort.DEFAULT,
    val availableClasses: Set<TaxClass> = emptySet(),
    /** True only before the catalogue import has produced anything to show (3.3). */
    val loading: Boolean = true,
    /** Offer to add a name absent from the unfiltered region. */
    val addableName: String? = null,
    val unfiltered: List<SpeciesSummary> = emptyList(),
) {
    val isFiltered: Boolean get() = query.isNotBlank() || !filters.isEmpty
}

/**
 * D106: the grid requires the query in a name. Folding ignores case, accents and punctuation;
 * word boundaries prevent an accidental match across the end of one word and the next (D82).
 */
internal fun matchesQuery(species: SpeciesSummary, query: String): Boolean =
    SearchMatch.containsWordwise(species.commonName, query) ||
        species.aliases.any { SearchMatch.containsWordwise(it, query) } ||
        species.scientificName?.let { SearchMatch.containsWordwise(it, query) } == true

internal fun matchesFilters(species: SpeciesSummary, filters: DexGridFilters): Boolean {
    if (!filters.collection.includes(species.kingdom)) return false
    if (filters.shinyOnly && species.shinyCount == 0) return false
    val caughtOk = when (filters.caught) {
        CaughtFilter.ALL -> true
        CaughtFilter.CAUGHT -> species.caught
        CaughtFilter.UNCAUGHT -> !species.caught
    }
    return caughtOk && (filters.taxClass == null || species.taxClass == filters.taxClass)
}

/** Keep the selected class visible even when the next region has no matching species. */
fun classChips(
    filters: DexGridFilters,
    available: Set<TaxClass> = TaxClass.entries.toSet(),
): List<TaxClass> = TaxClass.entries.filter {
    filters.collection.includes(it.kingdom) && (it == filters.taxClass || it in available)
}

fun filterSpecies(
    species: List<SpeciesSummary>,
    query: String,
    filters: DexGridFilters,
    sort: DexSort = DexSort.DEFAULT,
): List<SpeciesSummary> {
    val kept = species.filter { matchesQuery(it, query) && matchesFilters(it, filters) }
    return when (sort) {
        DexSort.DEX_NUMBER -> kept.sortedBy { it.dexNumber }
        DexSort.NAME -> kept.sortedWith(
            compareBy<SpeciesSummary, String>(String.CASE_INSENSITIVE_ORDER) { it.commonName }
                .thenBy { it.dexNumber },
        )
        DexSort.RATING -> kept.sortedWith(
            compareByDescending<SpeciesSummary> { it.bestRatingHalfStars }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.commonName }
                .thenBy { it.dexNumber },
        )
        DexSort.FIRST_SIGHTING -> kept.sortedWith(
            compareByDescending<SpeciesSummary> { it.caughtAt }
                .thenBy { it.dexNumber },
        )
    }
}

fun dexGridUiState(
    species: Flow<List<SpeciesSummary>>,
    progress: Flow<DexProgress>,
    query: Flow<String>,
    filters: Flow<DexGridFilters>,
    sort: Flow<DexSort> = flowOf(DexSort.DEFAULT),
): Flow<DexGridUiState> =
    combine(species, progress, query, filters, sort) { rows, totals, text, selected, order ->
        DexGridUiState(
            unfiltered = rows,
            regionLabel = totals.regionName,
            query = text,
            filters = selected,
            species = filterSpecies(rows, text, selected, order),
            sort = order,
            availableClasses = totals.perClass.map { it.first }.toSet(),
            loading = rows.isEmpty() && totals.totalSpecies == 0,
            addableName = addableNameFor(rows, text),
        )
    }

/**
 * D69. Whether the search names a species the dex does not hold, and so is something ＋ should
 * look up and add rather than open Register for.
 *
 * A name typed in full that no species contains word for word is a name to add.
 * Case, accents and punctuation still do not count, and neither does a
 * match that straddles two words (D82: "orca" is not in "Castor canadensis"). A held name said
 * in full at the start of a longer query is held too (D88: "cross orb weaver spider"), but not
 * one with words before it (D93: "zebra jumping spider" is not the Jumping Spider).
 */
internal fun addableNameFor(species: List<SpeciesSummary>, query: String): String? {
    if (SearchMatch.fold(query).isEmpty()) return null
    fun names(name: String) = SearchMatch.containsWordwise(name, query) || SearchMatch.nameWithinQuery(name, query)
    val held = species.any { summary ->
        names(summary.commonName) || summary.aliases.any(::names) || summary.scientificName?.let(::names) == true
    }
    return if (held) null else query.trim()
}

fun TaxClass.chipLabel(): String = when (this) {
    TaxClass.BIRD -> "Birds"
    TaxClass.MAMMAL -> "Mammals"
    TaxClass.REPTILE -> "Reptiles"
    TaxClass.AMPHIBIAN -> "Amphibians"
    TaxClass.FISH -> "Fish"
    TaxClass.INSECT -> "Insects"
    TaxClass.OTHER_INVERTEBRATE -> "Invertebrates"
    TaxClass.MUSHROOM -> "Mushrooms"
    TaxClass.BRACKET -> "Brackets"
    TaxClass.CACTUS -> "Cacti"
    TaxClass.OTHER_FUNGUS -> "Other fungi"
}
