package dev.tlong.biodex.data.repo

import androidx.room.withTransaction
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.db.SpeciesEcosystemCrossRef
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.UserSpeciesRecord

class RoomUserSpeciesStore(private val db: AppDatabase) : UserSpeciesStore {
    override suspend fun maxUserDexNumber(): Int? =
        db.speciesDao().maxUserDexNumber()

    override suspend fun userSpecies(speciesId: String): UserSpeciesRecord? {
        val row = db.speciesDao().speciesOnceById(speciesId) ?: return null
        if (row.source != SpeciesSource.USER) return null
        return row.toUserRecord()
    }

    override suspend fun upsertUserSpecies(record: UserSpeciesRecord, ecosystemIds: List<String>?) {
        db.withTransaction {
            db.speciesDao().upsert(record.toEntity())
            db.listUserSpecies(record.id, record.regionId, record.dexNumber)
            if (ecosystemIds != null) {
                // Replaced wholesale for this one species: the card's multi-select is the whole
                // truth about its ecosystems, and a null list means "leave them alone" (a
                // backfill never touches D10's manual pick).
                db.ecosystemDao().deleteMembershipsFor(listOf(record.id))
                if (ecosystemIds.isNotEmpty()) {
                    db.ecosystemDao().upsertMemberships(
                        ecosystemIds.distinct().map { SpeciesEcosystemCrossRef(record.id, it) },
                    )
                }
            }
        }
    }
}
