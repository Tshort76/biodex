package dev.tlong.biodex.data.repo

import dev.tlong.biodex.data.backup.BackupSpecies
import dev.tlong.biodex.data.catalogue.pairKingdomAndClass
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.db.EcosystemEntity
import dev.tlong.biodex.data.db.SpeciesEntity
import dev.tlong.biodex.data.db.SpeciesRegionEntity
import dev.tlong.biodex.domain.Ecosystem
import dev.tlong.biodex.domain.Lineage
import dev.tlong.biodex.domain.SpeciesFields
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.SpeciesUse
import dev.tlong.biodex.domain.UserSpeciesRecord
import dev.tlong.biodex.domain.keptUsesNote

/** D95: a user species is listed in its home dex, unless it was added in the All view. */
internal suspend fun AppDatabase.listUserSpecies(speciesId: String, regionId: String, dexNumber: Int) {
    if (regionId != ALL_REGIONS_ID) {
        speciesRegionDao().insertIfAbsent(SpeciesRegionEntity(speciesId, regionId, dexNumber))
    }
}

internal fun SpeciesEntity.toBackup(ecosystemIds: List<String>) = BackupSpecies(
    id = id,
    regionId = regionId,
    source = source.wireName,
    dexNumber = dexNumber,
    commonName = commonName,
    taxClass = taxClass.wireName,
    silhouetteRes = silhouetteRes,
    scientificName = scientificName,
    detailsPending = detailsPending,
    habitatText = habitatText,
    description = description,
    imageUrl = imageUrl,
    infoUrl = infoUrl,
    imageAttribution = imageAttribution,
    userEditedFields = userEditedFields,
    ecosystemIds = ecosystemIds,
    kingdom = kingdom.wireName,
    uses = uses,
    usesNote = usesNote,
    lineageKingdom = lineageKingdom,
    lineagePhylum = lineagePhylum,
    lineageClass = lineageClass,
    lineageOrder = lineageOrder,
    lineageFamily = lineageFamily,
)

internal fun BackupSpecies.toEntity(regionId: String) = SpeciesEntity(
    id = id,
    regionId = regionId,
    dexNumber = dexNumber,
    // Only user-added species are ever inserted by an import (`planImport`), so the source
    // is not read back from the archive: a file cannot talk this app into creating a
    // catalogue species the bundled asset does not have.
    source = SpeciesSource.USER,
    detailsPending = detailsPending,
    commonName = commonName,
    scientificName = scientificName,
    taxClass = pairedClass,
    kingdom = pairedKingdom,
    habitatText = habitatText,
    description = description,
    imageUrl = imageUrl,
    infoUrl = infoUrl,
    imageAttribution = imageAttribution,
    silhouetteRes = silhouetteRes,
    userEditedFields = userEditedFields,
    uses = restoredUses,
    // A note with no use behind it is dropped, so a hand-edited archive cannot produce a
    // species whose note has nowhere to render — but a `Caution:` sentence survives with no
    // tags, because a restore must not be the step that quietly loses a recorded toxicity.
    usesNote = keptUsesNote(usesNote, SpeciesUse.setFromWireNames(restoredUses)),
    // D36. Restored as written: an archive is the only record of a user-added species'
    // classification, and dropping it here would leave every restored species outside the
    // hop count until it happened to be opened online again.
    lineageKingdom = lineageKingdom,
    lineagePhylum = lineagePhylum,
    lineageClass = lineageClass,
    lineageOrder = lineageOrder,
    lineageFamily = lineageFamily,
)

/** An archive is a file a user could have edited, so the pairing invariant is re-checked. */
private val BackupSpecies.paired get() = pairKingdomAndClass(kingdom, taxClass)
private val BackupSpecies.pairedKingdom get() = paired.first
private val BackupSpecies.pairedClass get() = paired.second
private val BackupSpecies.restoredUses
    get() = SpeciesUse.setFromWireNames(uses).sortedBy { it.ordinal }.map { it.wireName }

/** Keep both directions in sync so a backfill preserves the user's edits. */
internal fun SpeciesEntity.toUserRecord() = UserSpeciesRecord(
    id = id,
    regionId = regionId,
    dexNumber = dexNumber,
    detailsPending = detailsPending,
    fields = SpeciesFields(
        commonName = commonName,
        scientificName = scientificName,
        kingdom = kingdom,
        taxClass = taxClass,
        habitatText = habitatText,
        description = description,
        imageUrl = imageUrl,
        imageAttribution = imageAttribution,
        infoUrl = infoUrl,
        uses = SpeciesUse.setFromWireNames(uses),
        usesNote = usesNote,
        lineage = Lineage(
            kingdom = lineageKingdom,
            phylum = lineagePhylum,
            taxonClass = lineageClass,
            order = lineageOrder,
            family = lineageFamily,
        ),
    ),
    userEditedFields = userEditedFields,
)

internal fun UserSpeciesRecord.toEntity() = SpeciesEntity(
    id = id,
    regionId = regionId,
    dexNumber = dexNumber,
    source = SpeciesSource.USER,
    detailsPending = detailsPending,
    commonName = fields.commonName,
    scientificName = fields.scientificName,
    taxClass = fields.taxClass,
    habitatText = fields.habitatText,
    description = fields.description,
    imageUrl = fields.imageUrl,
    infoUrl = fields.infoUrl,
    imageAttribution = fields.imageAttribution,
    silhouetteRes = fields.silhouetteRes,
    userEditedFields = userEditedFields,
    kingdom = fields.kingdom,
    uses = fields.uses.sortedBy { it.ordinal }.map { it.wireName },
    usesNote = fields.usesNote,
    lineageKingdom = fields.lineage.kingdom,
    lineagePhylum = fields.lineage.phylum,
    lineageClass = fields.lineage.taxonClass,
    lineageOrder = fields.lineage.order,
    lineageFamily = fields.lineage.family,
)

internal fun EcosystemEntity.toDomain() = Ecosystem(id, regionId, name, sortOrder)
