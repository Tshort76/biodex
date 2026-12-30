package dev.tlong.biodex.data.backup

import androidx.room.withTransaction
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.db.EntryEntity
import dev.tlong.biodex.data.db.SpeciesEcosystemCrossRef
import dev.tlong.biodex.data.repo.DEFAULT_REGION_ID
import dev.tlong.biodex.data.repo.listUserSpecies
import dev.tlong.biodex.data.repo.toBackup
import dev.tlong.biodex.data.repo.toDomain
import dev.tlong.biodex.data.repo.toEntity
import dev.tlong.biodex.data.repo.validatedCapture
import dev.tlong.biodex.domain.USER_DEX_NUMBER_BASE

class RoomBackupStore(private val db: AppDatabase) : BackupStore {
    /** D94: every region's rows, each species carrying its own region id. */
    override suspend fun backupSnapshot(): BackupSnapshot {
        val species = db.speciesDao().allSpeciesOnce()
        val ecosystemsBySpecies = db.ecosystemDao().allMembershipsOnce()
            .groupBy({ it.speciesId }, { it.ecosystemId })
        return BackupSnapshot(
            regionId = DEFAULT_REGION_ID,
            species = species.map { it.toBackup(ecosystemsBySpecies[it.id].orEmpty()) },
            entries = db.entryDao().entriesOnce().map {
                BackupEntry(it.speciesId, it.caughtAt, it.favoriteCaptureId, it.preferOwnPhoto)
            },
            captures = db.captureDao().capturesOnce().map { it.toDomain() },
        )
    }

    override suspend fun localSnapshot(): LocalSnapshot {
        // Across every region: a U-number free in all of them is free in the one the species
        // lands in, so the restore never needs to know which region it is filling.
        val species = db.speciesDao().allSpeciesOnce()
        return LocalSnapshot(
            speciesSources = species.associate { it.id to it.source },
            usedUserDexNumbers = species.filter { it.dexNumber > USER_DEX_NUMBER_BASE }
                .map { it.dexNumber }
                .toSet(),
            captureIds = db.captureDao().captureIdsOnce().toSet(),
            entries = db.entryDao().entriesOnce()
                .associate {
                    it.speciesId to LocalEntry(it.caughtAt, it.favoriteCaptureId, it.preferOwnPhoto)
                },
            ecosystemIds = db.ecosystemDao().allEcosystemsOnce().map { it.id }.toSet(),
        )
    }

    override suspend fun applyImport(plan: ImportPlan) {
        db.withTransaction {
            // Species first: both captures and entries carry a foreign key to it.
            // An archive written before D94 names no region per species; all of it is Pacific.
            plan.speciesToInsert.forEach {
                val regionId = it.regionId ?: DEFAULT_REGION_ID
                db.speciesDao().upsert(it.toEntity(regionId))
                db.listUserSpecies(it.id, regionId, it.dexNumber)
            }
            plan.memberships.forEach { (speciesId, ecosystemIds) ->
                if (ecosystemIds.isNotEmpty()) {
                    db.ecosystemDao().upsertMemberships(
                        ecosystemIds.map { SpeciesEcosystemCrossRef(speciesId, it) },
                    )
                }
            }
            plan.capturesToInsert.forEach { db.captureDao().upsert(db.validatedCapture(it.capture)) }
            plan.entriesToWrite.forEach {
                db.entryDao().upsert(
                    EntryEntity(
                        speciesId = it.speciesId,
                        caughtAt = it.caughtAt,
                        favoriteCaptureId = it.favoriteCaptureId,
                        preferOwnPhoto = it.preferOwnPhoto,
                    ),
                )
            }
            // D75: an archive written before v24 carries registration dates.
            db.entryDao().syncAllCaughtAt()
        }
    }
}
