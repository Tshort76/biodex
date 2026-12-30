package dev.tlong.biodex.ui.stats

import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.domain.DexProgress
import dev.tlong.biodex.domain.EcosystemProgress
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.Meter
import dev.tlong.biodex.domain.RatedPhoto
import kotlinx.coroutines.flow.flowOf
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.domain.TaxClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Frame 5 of `mockup.html` as data (M15/S08), composed by a pure function so the numbers can
 * be checked without a device — which matters here more than on any other screen, because
 * the slice's phone check is "the stats reconcile with the grid by hand-count".
 *
 * The counting rule, from D9 as revised by D29:
 *  - **A caught species is a caught species, whoever put it in the dex.** 49 / 122 is the
 *    catalogue's 120 animals plus the two the user added themselves.
 *  - [userAdded] says how many of those are the user's own, for the summary line only.
 *    `DexProgressMath` decides all of it; this file only renders what it decided.
 */

data class StatsUiState(
    val regionLabel: String = "",
    /** The animal meter. It heads the screen beside [nonAnimals]. */
    val overall: Meter = Meter(0, 0, 0),
    val nonAnimals: Meter = Meter(0, 0, 0),
    val ecosystems: List<EcosystemProgress> = emptyList(),
    val classes: List<ClassRow> = emptyList(),
    val recent: List<RecentCatch> = emptyList(),
    val missingSketches: List<String> = emptyList(),
    val shinySpecies: Int = 0,
    val shinySightings: Int = 0,
    val photography: PhotographyStats = PhotographyStats(),
    /** Epoch millis of the newest *first* catch, or null when nothing is caught. */
    val lastCatchAt: Long? = null,
    val loading: Boolean = true,
) {
    /** The mockup's `39% caught`, rounded down so 119/120 never reads as 100%. */
    val percentCaught: Int
        get() = if (overall.total == 0) 0 else overall.caught * 100 / overall.total

    val showNonAnimals: Boolean get() = nonAnimals.total > 0

    /** How many caught species are the user's own, across every kingdom (D29, 11.4). */
    val userAdded: Int get() = overall.userAdded + nonAnimals.userAdded

    /**
     * 11.4's "By class" groups. `perClass` carries only classes the catalogue actually has,
     * so a group with nothing in it is an empty list and its sub-header is not drawn.
     */
    val animalClasses: List<ClassRow>
        get() = classes.filter { it.taxClass.kingdom == Kingdom.ANIMAL }

    val nonAnimalClasses: List<ClassRow>
        get() = classes.filter { it.taxClass.kingdom != Kingdom.ANIMAL }
}

data class ClassRow(val taxClass: TaxClass, val label: String, val meter: Meter)

/**
 * One tile of the "recently caught" strip. It is a *species*, not a capture: S08 asks for
 * recently caught things and for the date of the last new catch, so adding a second photo
 * of a bird caught last spring must not push it back to the front of the strip, and must
 * not move the last-catch date.
 */
data class RecentCatch(
    val speciesId: String,
    val commonName: String,
    val caughtAt: Long,
    val thumbPath: String?,
    val framing: PhotoFraming? = null,
    val silhouetteRes: String,
    val taxClass: TaxClass,
)

/** How many tiles the strip holds. The mockup shows four; the row scrolls. */
const val RECENT_CATCH_LIMIT = 12

fun statsUiState(
    progress: Flow<DexProgress>,
    species: Flow<List<SpeciesSummary>>,
    photos: Flow<List<RatedPhoto>> = flowOf(emptyList()),
): Flow<StatsUiState> = combine(progress, species, photos) { dexProgress, allSpecies, rated ->
    buildStatsUiState(dexProgress, allSpecies, rated)
}

fun buildStatsUiState(
    progress: DexProgress,
    species: List<SpeciesSummary>,
    photos: List<RatedPhoto> = emptyList(),
): StatsUiState {
    val caught = species.filter { it.caughtAt != null }.sortedByDescending { it.caughtAt }
    return StatsUiState(
        regionLabel = progress.regionName,
        shinySpecies = species.count { it.shinyCount > 0 },
        shinySightings = species.sumOf { it.shinyCount },
        missingSketches = species.filter { it.sketchId == null }.map {
            listOfNotNull(it.commonName, it.scientificName, it.id).joinToString(" · ")
        },
        overall = progress.animals,
        photography = photographyStats(species.mapTo(mutableSetOf()) { it.id }, photos),
        nonAnimals = progress.nonAnimals,
        ecosystems = progress.perEcosystem,
        classes = progress.perClass.map { (taxClass, meter) ->
            ClassRow(taxClass, classLabel(taxClass), meter)
        },
        recent = caught.take(RECENT_CATCH_LIMIT).map { summary ->
            RecentCatch(
                speciesId = summary.id,
                commonName = summary.commonName,
                caughtAt = summary.caughtAt!!,
                thumbPath = summary.thumbPath,
                framing = summary.coverFraming,
                silhouetteRes = summary.silhouetteRes,
                taxClass = summary.taxClass,
            )
        },
        lastCatchAt = caught.firstOrNull()?.caughtAt,
        loading = species.isEmpty() && progress.totalSpecies == 0,
    )
}

/**
 * Seven bars, not the mockup's six. The mockup merges insects with other invertebrates
 * under "Invertebrates"; the catalogue, the filter chips and the silhouettes all treat them
 * as separate classes, and a stats screen that groups differently from the grid it is meant
 * to reconcile with is a screen that makes the user do arithmetic.
 */
fun classLabel(taxClass: TaxClass): String = when (taxClass) {
    TaxClass.BIRD -> "Birds"
    TaxClass.MAMMAL -> "Mammals"
    TaxClass.REPTILE -> "Reptiles"
    TaxClass.AMPHIBIAN -> "Amphibians"
    TaxClass.FISH -> "Fish"
    TaxClass.INSECT -> "Insects"
    TaxClass.OTHER_INVERTEBRATE -> "Other invertebrates"
    TaxClass.MUSHROOM -> "Mushrooms"
    TaxClass.BRACKET -> "Brackets"
    TaxClass.CACTUS -> "Cacti"
    TaxClass.OTHER_FUNGUS -> "Other fungi"
}

data class PhotographyStats(
    val counts: List<Int> = List(6) { 0 },
    val threeStarSpecies: Int = 0,
    val improvedSpecies: Int = 0,
)

internal fun photographyStats(region: Set<String>, photos: List<RatedPhoto>): PhotographyStats {
    val counts = IntArray(6)
    val best = mutableMapOf<String, Int>()
    val improved = mutableSetOf<String>()
    for ((id, score) in photos) {
        if (id !in region) continue
        counts[score - 1]++
        val previous = best[id]
        if (previous != null && score > previous) improved.add(id)
        best[id] = maxOf(previous ?: 0, score)
    }
    return PhotographyStats(counts.toList(), best.values.count { it == 6 }, improved.size)
}
