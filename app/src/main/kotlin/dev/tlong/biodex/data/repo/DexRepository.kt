package dev.tlong.biodex.data.repo

import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.db.EcosystemEntity
import dev.tlong.biodex.data.db.SpeciesEntity
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.DexProgress
import dev.tlong.biodex.domain.DexProgressMath
import dev.tlong.biodex.domain.Ecosystem
import dev.tlong.biodex.domain.Entry
import dev.tlong.biodex.domain.RangeGrid
import dev.tlong.biodex.domain.Region
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.domain.SpeciesSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/** The region a fresh install opens on, and the region of any row written before D94. */
const val DEFAULT_REGION_ID = "pacific"

/**
 * D95: the region picker's All view — every species in every dex. Never a row in `regions`;
 * a species added while it is on screen takes it as its home and joins no regional dex.
 */
const val ALL_REGIONS_ID = "all"
const val ALL_REGIONS_NAME = "All regions"

/** Collection reads shared by the grid, stats and all loaded detail pages. */
@OptIn(ExperimentalCoroutinesApi::class)
class DexRepository(
    private val db: AppDatabase,
    private val scope: CoroutineScope,
    private val activeRegion: StateFlow<String> = MutableStateFlow(DEFAULT_REGION_ID),
    sexTrackingOverrides: StateFlow<Map<String, Boolean>> = MutableStateFlow(emptyMap()),
    sketchAssets: () -> Set<String> = { emptySet() },
) {
    private val assets by lazy(sketchAssets)

    private fun <T> Flow<T>.shared() =
        distinctUntilChanged().shareIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)

    private val entryStatusFlow = db.entryDao().observeEntryStatuses().shared()
    private val membershipFlow = db.ecosystemDao().observeAllMemberships().shared()
    private val regionRows = db.regionDao().observeRegions().shared()

    private data class RegionView(
        val id: String,
        val name: String,
        val species: List<SpeciesEntity>,
        val ecosystems: List<Ecosystem>,
        val sketches: SketchIndex,
        val allById: Map<String, SpeciesEntity>,
        val regions: List<Region>,
    )

    // Keep the region and its rows together through a switch, even with replay.
    private val regionView = activeRegion.flatMapLatest { id ->
        combine(
            db.speciesDao().observeAllSpecies(),
            db.speciesRegionDao().observeAll(),
            regionRows,
            ecosystemRows(id),
        ) { species, listings, regions, ecosystems ->
            val byId = species.associateBy { it.id }
            val byRegion = listings.groupBy { it.regionId }
            RegionView(
                id = id,
                name = if (id == ALL_REGIONS_ID) ALL_REGIONS_NAME else regions.find { it.id == id }?.name.orEmpty(),
                species = dexView(id, species, listings, regions.map { it.id }),
                ecosystems = ecosystems.map { it.toDomain() },
                sketches = SketchIndex(species, assets),
                allById = byId,
                regions = regions.map { region ->
                    val classes = byRegion[region.id].orEmpty().mapNotNullTo(mutableSetOf()) { byId[it.speciesId]?.taxClass }
                    Region(region.id, region.name, classes)
                } + Region(ALL_REGIONS_ID, ALL_REGIONS_NAME, species.mapTo(mutableSetOf()) { it.taxClass }),
            )
        }
    }.shared()

    private fun ecosystemRows(regionId: String): Flow<List<EcosystemEntity>> =
        if (regionId == ALL_REGIONS_ID) {
            // Region by region, renumbered so a sort by `sortOrder` keeps that order.
            db.ecosystemDao().observeAllEcosystems()
                .map { rows -> rows.mapIndexed { i, row -> row.copy(sortOrder = i + 1) } }
        } else {
            db.ecosystemDao().observeEcosystems(regionId)
        }

    fun regions(): Flow<List<Region>> = regionView.map { it.regions }.distinctUntilChanged()

    private val grid = regionRows.map { regions ->
        val region = regions.firstOrNull()
        RangeGrid.fromMask(region?.landMask, region?.rangeGridWidth ?: 0, region?.rangeGridHeight ?: 0)
    }.shared()

    fun rangeGrid(): Flow<RangeGrid> = grid

    private val summaryIndex = combine(membershipFlow, entryStatusFlow, sexTrackingOverrides, ::SummaryIndex).shared()
    private val summaries = combine(regionView, summaryIndex) { view, index ->
        view.species.map { index.summary(it, view.sketches.resolve(it)) }
    }.shared()

    fun speciesSummaries(): Flow<List<SpeciesSummary>> = summaries

    fun ecosystems(): Flow<List<Ecosystem>> = regionView.map { it.ecosystems }.distinctUntilChanged()

    private val progress = combine(regionView, membershipFlow, entryStatusFlow) { view, memberships, statuses ->
        val caught = statuses.map { it.speciesId }.toSet()
        DexProgressMath.compute(
            regionId = view.id,
            regionName = view.name,
            species = view.species.map {
                DexProgressMath.SpeciesRow(it.id, it.source, it.taxClass, it.kingdom, it.id in caught)
            },
            memberships = memberships.map { DexProgressMath.MembershipRow(it.speciesId, it.ecosystemId) },
            ecosystems = view.ecosystems,
        )
    }.shared()

    fun dexProgress(): Flow<DexProgress> = progress

    /**
     * Numbered as the dex on screen numbers it, or by its home dex when that one does not list
     * it — a detail opened from Recent or Nearest stays whole whichever dex is on screen.
     */
    fun speciesDetail(speciesId: String): Flow<SpeciesDetail?> =
        combine(regionView, summaryIndex) { view, index ->
            val species = view.species.firstOrNull { it.id == speciesId }
                ?: view.allById[speciesId] ?: return@combine null
            SpeciesDetail(
                summary = index.summary(species, view.sketches.resolve(species)),
                habitatText = species.habitatText,
                description = species.description,
                imageUrl = species.imageUrl,
                infoUrl = species.infoUrl,
                imageAttribution = species.imageAttribution,
                usesNote = species.usesNote,
                userEditedFields = species.userEditedFields,
                rangeCells = species.rangeCells,
            )
        }.distinctUntilChanged()

    fun ratedPhotos() = db.captureDao().observeRatedPhotos()

    fun photos(): Flow<List<Capture>> =
        db.captureDao().observePhotos().map { rows -> rows.map { it.toDomain() } }

    fun captures(speciesId: String): Flow<List<Capture>> =
        db.captureDao().observeCaptures(speciesId).map { rows -> rows.map { it.toDomain() } }

    /** D68: the places already on this collection's sightings, most recent first. */
    fun placeLabels(limit: Int = 40): Flow<List<String>> =
        db.captureDao().observePlaceLabels(limit)

    fun entry(speciesId: String): Flow<Entry?> =
        combine(db.entryDao().observeEntry(speciesId), entryStatusFlow) { entry, statuses ->
            entry?.let {
                Entry(
                    speciesId = it.speciesId,
                    caughtAt = it.caughtAt,
                    favoriteCaptureId = it.favoriteCaptureId,
                    captureCount = statuses.firstOrNull { s -> s.speciesId == it.speciesId }
                        ?.captureCount ?: 0,
                    preferOwnPhoto = it.preferOwnPhoto,
                )
            }
        }

    fun capture(captureId: String): Flow<Capture?> =
        db.captureDao().observeCapture(captureId).map { it?.toDomain() }
}
