package dev.tlong.biodex.data.repo

import dev.tlong.biodex.domain.UserSpeciesRecord

/** Writes user species and replaces memberships for the edited species only. */
interface UserSpeciesStore {

    /** Null when no user-added species exists yet; the first one becomes 9001 (U01). Global (D95). */
    suspend fun maxUserDexNumber(): Int?

    suspend fun userSpecies(speciesId: String): UserSpeciesRecord?

    /** One transaction: the species row plus its ecosystem memberships. */
    suspend fun upsertUserSpecies(record: UserSpeciesRecord, ecosystemIds: List<String>?)
}
