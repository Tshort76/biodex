package dev.tlong.biodex.data.backup

import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.data.photo.localCopyRelativePath
import dev.tlong.biodex.data.photo.thumbnailRelativePath
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Coordinates
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.PhotoReference
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.USER_DEX_NUMBER_BASE

/**
 * The merge rules for restoring an S01 archive, as one pure function.
 *
 * Three properties matter more than anything else here, and each one is a unit test:
 *
 *  - **An import never destroys.** Nothing in an [ImportPlan] deletes or overwrites an
 *    existing species, entry or capture. A species id the database already knows is left
 *    exactly as it is; a capture id it already knows is skipped, so importing the same
 *    archive twice changes nothing the second time.
 *  - **An import never resurrects a grant.** No plan mentions a persistable URI permission.
 *    A restored photo is an app-owned local copy (S03's mechanism, reused); the archived
 *    `photoUri` is carried for provenance only, and on a new phone it will simply resolve
 *    as `Revoked` and offer a re-link — which is the truth about it.
 *  - **A restored entry never points at a capture that is not there.** `favoriteCaptureId`
 *    carries no foreign key (ARCHITECTURE.md 3.4), so the plan validates it itself.
 */

/** Everything the merge needs to know about the database it is merging into. */
data class LocalSnapshot(
    val speciesSources: Map<String, SpeciesSource> = emptyMap(),
    val usedUserDexNumbers: Set<Int> = emptySet(),
    val captureIds: Set<String> = emptySet(),
    val entries: Map<String, LocalEntry> = emptyMap(),
    /**
     * The seven ecosystems this install knows. An archived membership naming anything else
     * is dropped: `species_ecosystems` has a foreign key to `ecosystems`, so writing one
     * would fail the transaction and lose the whole import.
     */
    val ecosystemIds: Set<String> = emptySet(),
)

data class LocalEntry(
    val caughtAt: Long,
    val favoriteCaptureId: String?,
    val preferOwnPhoto: Boolean = false,
)

data class ImportPlan(
    /** User-added species the database has never seen, renumbered where necessary. */
    val speciesToInsert: List<BackupSpecies>,
    /** Ecosystem memberships, for inserted species only (D10: never touched otherwise). */
    val memberships: Map<String, List<String>>,
    val entriesToWrite: List<BackupEntry>,
    val capturesToInsert: List<PlannedCapture>,
    val report: ImportReport,
) {
    /** ZIP entry name → path relative to `filesDir`, for the extraction pass. */
    val filesToRestore: Map<String, String>
        get() = buildMap {
            capturesToInsert.forEach { planned ->
                // A photoless capture has no thumbnail path, so it can name no thumbnail
                // entry either; the pair is null together or set together (M41).
                planned.thumbEntry?.let { entry ->
                    planned.capture.thumbPath?.let { put(entry, it) }
                }
                planned.photoEntry?.let { entry ->
                    planned.capture.localCopyPath?.let { put(entry, it) }
                }
            }
        }
}

data class PlannedCapture(
    val capture: Capture,
    val thumbEntry: String?,
    val photoEntry: String?,
)

data class ImportReport(
    val speciesAdded: Int = 0,
    val entriesAdded: Int = 0,
    val entriesMerged: Int = 0,
    val capturesAdded: Int = 0,
    val capturesAlreadyPresent: Int = 0,
    /** Captures whose species is not in this install's catalogue and could not be created. */
    val capturesWithoutSpecies: Int = 0,
    val photosRestored: Int = 0,
    val thumbnailsRestored: Int = 0,
    /** Curated species the archive references that this install does not have. */
    val unknownCuratedSpecies: List<String> = emptyList(),
    /**
     * D59: user-added plants in an archive written before the plants left. Never restored —
     * `Kingdom.PLANT` is gone, and a row that came back under the enum's fallback would be an
     * animal numbered like a plant. Their captures count under [capturesWithoutSpecies].
     */
    val plantSpeciesSkipped: Int = 0,
)

fun planImport(manifest: BackupManifest, local: LocalSnapshot): ImportPlan {
    val assignedDexNumbers = local.usedUserDexNumbers.toMutableSet()
    val speciesToInsert = mutableListOf<BackupSpecies>()
    val memberships = mutableMapOf<String, List<String>>()
    val unknownCurated = mutableListOf<String>()
    var plantsSkipped = 0

    manifest.species.forEach { species ->
        if (local.speciesSources.containsKey(species.id)) return@forEach
        // Checked on the raw wire strings, before any enum sees them: `Kingdom.fromWireName`
        // would answer `ANIMAL` for "plant", and `TaxClass.fromWireName` "other_invertebrate"
        // for "tree", and the row would be created as neither thing it was (D59).
        if (isRetiredPlant(species.kingdom, species.taxClass)) {
            plantsSkipped++
            return@forEach
        }
        if (SpeciesSource.fromWireName(species.source) == SpeciesSource.USER) {
            val dexNumber = nextFreeUserDexNumber(assignedDexNumbers)
            assignedDexNumbers += dexNumber
            speciesToInsert += species.copy(
                dexNumber = dexNumber,
                regionId = species.regionId ?: manifest.regionId,
            )
            memberships[species.id] =
                species.ecosystemIds.distinct().filter { it in local.ecosystemIds }
        } else {
            // A curated species belongs to the bundled catalogue, which owns its dex number
            // and its text. Inventing one here would create a species this build's asset
            // does not have, which the next catalogue import would then be unable to
            // reconcile. Its captures are reported as unrestorable instead.
            unknownCurated += species.id
        }
    }

    val availableSpecies = local.speciesSources.keys + speciesToInsert.map { it.id }

    var alreadyPresent = 0
    var withoutSpecies = 0
    val capturesToInsert = manifest.captures.mapNotNull { archived ->
        when {
            archived.id in local.captureIds -> {
                alreadyPresent++
                null
            }

            archived.speciesId !in availableSpecies -> {
                withoutSpecies++
                null
            }

            else -> PlannedCapture(
                capture = Capture(
                    id = archived.id,
                    speciesId = archived.speciesId,
                    // Keep the URI for relinking, never assume its grant survived a restore.
                    photo = archived.photoUri?.let { uri ->
                        PhotoReference(
                            uri,
                            thumbnailRelativePath(archived.id),
                            archived.photoEntry?.let { localCopyRelativePath(archived.id) },
                        )
                    },
                    takenAt = archived.takenAt,
                    coordinates = Coordinates.from(archived.lat, archived.lng),
                    locationLabel = archived.locationLabel,
                    note = archived.note,
                    createdAt = archived.createdAt,
                    metadata = SightingMetadata(
                        SightingSex.fromStoredName(archived.sex),
                        InsectStage.fromStoredName(archived.insectStage),
                        PhotoRating.from(archived.ratingHalfStars),
                        PhotoFraming.decode(archived.framing).takeIf { archived.photoUri != null },
                        shiny = archived.shiny,
                    ),
                ),
                thumbEntry = archived.thumbEntry,
                photoEntry = archived.photoEntry,
            )
        }
    }

    val insertedCaptureIds = capturesToInsert.map { it.capture.id }.toSet()
    val captureIdsAfterMerge = local.captureIds + insertedCaptureIds
    val capturedSpeciesAfterMerge = capturesToInsert.map { it.capture.speciesId }.toSet()

    var entriesAdded = 0
    var entriesMerged = 0
    val entriesToWrite = manifest.entries.mapNotNull { archived ->
        if (archived.speciesId !in availableSpecies) return@mapNotNull null
        val existing = local.entries[archived.speciesId]
        if (existing != null) {
            // Keep the local entry's identity, its favorite and its picture preference; the
            // only thing an archive can legitimately improve is the catch date, and only by
            // making it earlier.
            val caughtAt = minOf(existing.caughtAt, archived.caughtAt)
            if (caughtAt == existing.caughtAt) return@mapNotNull null
            entriesMerged++
            BackupEntry(archived.speciesId, caughtAt, existing.favoriteCaptureId, existing.preferOwnPhoto)
        } else {
            // An entry with no captures on either side would render as a caught species
            // with nothing behind it; skip it rather than invent a catch.
            if (archived.speciesId !in capturedSpeciesAfterMerge) return@mapNotNull null
            entriesAdded++
            BackupEntry(
                speciesId = archived.speciesId,
                caughtAt = archived.caughtAt,
                favoriteCaptureId = archived.favoriteCaptureId?.takeIf { it in captureIdsAfterMerge },
                preferOwnPhoto = archived.preferOwnPhoto,
            )
        }
    }

    return ImportPlan(
        speciesToInsert = speciesToInsert,
        memberships = memberships,
        entriesToWrite = entriesToWrite,
        capturesToInsert = capturesToInsert,
        report = ImportReport(
            speciesAdded = speciesToInsert.size,
            entriesAdded = entriesAdded,
            entriesMerged = entriesMerged,
            capturesAdded = capturesToInsert.size,
            capturesAlreadyPresent = alreadyPresent,
            capturesWithoutSpecies = withoutSpecies,
            photosRestored = capturesToInsert.count { it.photoEntry != null },
            thumbnailsRestored = capturesToInsert.count { it.thumbEntry != null },
            unknownCuratedSpecies = unknownCurated,
            plantSpeciesSkipped = plantsSkipped,
        ),
    )
}

/**
 * The import counterpart of `buildManifest`'s honesty rule: rows are written from what was
 * actually extracted, not from what the manifest promised. A capture whose full-size photo
 * failed to extract loses its `localCopyPath`, so nothing in the database claims a local
 * copy that is not on disk — the capture simply restores as thumbnail-plus-broken-reference,
 * which is a state M12 already handles.
 */
fun withRestoredFiles(plan: ImportPlan, restoredEntries: Set<String>): ImportPlan {
    val captures = plan.capturesToInsert.map { planned ->
        val photoRestored = planned.photoEntry != null && planned.photoEntry in restoredEntries
        val thumbRestored = planned.thumbEntry != null && planned.thumbEntry in restoredEntries
        planned.copy(
            capture = planned.capture.copy(
                photo = planned.capture.photo?.let { if (photoRestored) it else it.copy(localCopyPath = null) },
            ),
            photoEntry = planned.photoEntry.takeIf { photoRestored },
            thumbEntry = planned.thumbEntry.takeIf { thumbRestored },
        )
    }
    return plan.copy(
        capturesToInsert = captures,
        report = plan.report.copy(
            photosRestored = captures.count { it.photoEntry != null },
            thumbnailsRestored = captures.count { it.thumbEntry != null },
        ),
    )
}

/**
 * Every restored user species is renumbered; the archived number is never kept.
 *
 * U-numbers were unique per region by a database index until D96, so an archive's numbering could
 * never be trusted against a database that already had user species of its own — allocation
 * was always the fallback. The BioDex base move from 1000 to 9000 makes it the only path
 * (ARCHITECTURE.md 11.1): a v3 archive's 1001 now sits below the plant range, where it
 * would sort among the plants and display as a negative U-number. Species are allocated in
 * manifest order, which the export writes in dex order, so the archive's ordering survives
 * even though its numbers do not.
 */
private fun nextFreeUserDexNumber(taken: Set<Int>): Int {
    var candidate = maxOf(USER_DEX_NUMBER_BASE, taken.maxOrNull() ?: USER_DEX_NUMBER_BASE) + 1
    while (candidate in taken) candidate++
    return candidate
}

/** The v6–v20 plant vocabulary, as the archive spells it (D59). */
internal fun isRetiredPlant(kingdom: String?, taxClass: String?): Boolean =
    kingdom?.trim()?.lowercase() == "plant" ||
        taxClass?.trim()?.lowercase() in RETIRED_PLANT_CLASSES

private val RETIRED_PLANT_CLASSES = setOf("tree", "shrub", "herb", "fern")
