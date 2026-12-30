package dev.tlong.biodex.data.catalogue

import androidx.room.withTransaction
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.domain.SpeciesSource

internal suspend fun moveSightings(db: AppDatabase, from: String, into: String) {
    val moving = db.entryDao().entryOnce(from)
    if (moving != null) {
        val held = db.entryDao().entryOnce(into)
        db.entryDao().upsert(
            held?.copy(
                favoriteCaptureId = held.favoriteCaptureId ?: moving.favoriteCaptureId,
                preferOwnPhoto = held.preferOwnPhoto || moving.preferOwnPhoto,
            ) ?: moving.copy(speciesId = into),
        )
    }
    db.captureDao().moveToSpecies(from, into)
}

/** Only an explicitly selected user card can be removed. Recheck both rows under the lock. */
internal suspend fun mergeDuplicate(db: AppDatabase, from: String, into: String) = db.withTransaction {
    val source = db.speciesDao().speciesOnceById(from) ?: return@withTransaction false
    val target = db.speciesDao().speciesOnceById(into) ?: return@withTransaction false
    if (source.source != SpeciesSource.USER || target.source != SpeciesSource.CURATED ||
        source.kingdom != target.kingdom) return@withTransaction false

    val listings = db.speciesRegionDao().allOnce().filter { it.speciesId == from }
    moveSightings(db, from, into)
    db.speciesDao().deleteByIds(listOf(from))
    listings.forEach { db.speciesRegionDao().insertIfAbsent(it.copy(speciesId = into)) }
    db.entryDao().syncCaughtAt(into)
    true
}
