package dev.tlong.biodex.data.repo

import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.data.db.EntryStatusRow
import dev.tlong.biodex.data.db.SpeciesEcosystemCrossRef
import dev.tlong.biodex.data.db.SpeciesEntity
import dev.tlong.biodex.data.db.SpeciesRegionEntity
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.Lineage
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.SpeciesSummary
import dev.tlong.biodex.domain.SpeciesUse
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.domain.storedDexNumber
import dev.tlong.biodex.domain.validRatingHalfStars

/**
 * D95: the species one dex shows, each carrying its number in that dex. A regional dex is the
 * rows `species_regions` lists for it. The All view is every row, numbered national-dex style:
 * per kingdom, each curated species in the order of the first region (by [regionOrder]) that
 * lists it, then its number there. A user species keeps its U-number, which is global.
 */
internal fun dexView(
    regionId: String,
    species: List<SpeciesEntity>,
    listings: List<SpeciesRegionEntity>,
    regionOrder: List<String>,
): List<SpeciesEntity> {
    if (regionId != ALL_REGIONS_ID) {
        val numbers = listings.filter { it.regionId == regionId }.associate { it.speciesId to it.dexNumber }
        return species.mapNotNull { row -> numbers[row.id]?.let { row.copy(dexNumber = it) } }
            .sortedBy { it.dexNumber }
    }
    val rank = regionOrder.withIndex().associate { (i, id) -> id to i }
    val firstListing = listings.groupBy { it.speciesId }.mapValues { (_, rows) ->
        rows.minWith(compareBy({ rank[it.regionId] ?: Int.MAX_VALUE }, { it.dexNumber }))
    }
    val (curated, user) = species.partition { it.source == SpeciesSource.CURATED }
    val numbered = curated.groupBy { it.kingdom }.flatMap { (kingdom, rows) ->
        rows.sortedWith(
            compareBy(
                { firstListing[it.id]?.let { l -> rank[l.regionId] } ?: Int.MAX_VALUE },
                { firstListing[it.id]?.dexNumber ?: it.dexNumber },
            ),
        ).mapIndexed { i, row -> row.copy(dexNumber = storedDexNumber(kingdom, i + 1)) }
    }
    return (numbered + user).sortedBy { it.dexNumber }
}

/** Build the joins once for all visible and preloaded species. */
internal class SummaryIndex(
    memberships: List<SpeciesEcosystemCrossRef>,
    statuses: List<EntryStatusRow>,
    private val dimorphicSpecies: Set<String> = emptySet(),
) {
    private val ecosystemsBySpecies = memberships.groupBy({ it.speciesId }, { it.ecosystemId })
    private val statusBySpecies = statuses.associateBy { it.speciesId }

    fun summary(row: SpeciesEntity, sketchId: String? = row.id.takeIf { row.source == SpeciesSource.CURATED }): SpeciesSummary {
        val status = statusBySpecies[row.id]
        val custom = row.kingdom == dev.tlong.biodex.domain.Kingdom.ANIMAL && row.id in dimorphicSpecies
        return SpeciesSummary(
            customDimorphism = custom,
            id = row.id,
            sketchId = sketchId,
            coverCaptureId = status?.coverCaptureId,
            shinyCount = status?.shinyCount ?: 0,
            coverFraming = PhotoFraming.decode(status?.coverFraming),
            regionId = row.regionId,
            dexNumber = row.dexNumber,
            source = row.source,
            detailsPending = row.detailsPending,
            commonName = row.commonName,
            scientificName = row.scientificName,
            taxClass = row.taxClass,
            kingdom = row.kingdom,
            uses = SpeciesUse.setFromWireNames(row.uses),
            silhouetteRes = row.silhouetteRes,
            ecosystemIds = ecosystemsBySpecies[row.id].orEmpty(),
            caughtAt = status?.caughtAt,
            thumbPath = status?.thumbPath,
            imageUrl = row.imageUrl,
            captureCount = status?.captureCount ?: 0,
            bestRatingHalfStars = validRatingHalfStars(status?.bestRatingHalfStars),
            preferOwnPhoto = status?.preferOwnPhoto ?: false,
            sexingHint = row.sexingHint,
            recordedInsectStages = if (row.taxClass != TaxClass.INSECT) emptySet() else buildSet {
                if (status?.larvaRecorded == true) add(InsectStage.LARVA)
                if (status?.adultRecorded == true) add(InsectStage.ADULT)
            },
            recordedSexes = if (!custom && row.sexingHint == null) emptySet() else buildSet {
                if (status?.maleRecorded == true) add(SightingSex.MALE)
                if (status?.femaleRecorded == true) add(SightingSex.FEMALE)
            },
            // D36: five columns in, one value out, so nothing downstream has to know the
            // path was ever stored flat.
            lineage = Lineage(
                kingdom = row.lineageKingdom,
                phylum = row.lineagePhylum,
                taxonClass = row.lineageClass,
                order = row.lineageOrder,
                family = row.lineageFamily,
            ),
        )
    }
}

/** Resolve additions across regions. Never guess from a common name. */
internal class SketchIndex(rows: List<SpeciesEntity>, private val assets: Set<String>) {
    private val spaces = Regex("""\s+""")
    private fun key(row: SpeciesEntity) = row.scientificName?.trim()?.lowercase()
        ?.takeIf { it.isNotEmpty() }?.replace(spaces, "-")

    private val byName = rows.filter { it.source == SpeciesSource.CURATED && it.id in assets }
        .groupBy(::key).mapValues { (_, matches) -> matches.singleOrNull()?.id }

    fun resolve(row: SpeciesEntity): String? {
        if (row.id in assets) return row.id
        val name = key(row) ?: return null
        return byName[name] ?: "taxon-$name".takeIf { it in assets }
    }
}
