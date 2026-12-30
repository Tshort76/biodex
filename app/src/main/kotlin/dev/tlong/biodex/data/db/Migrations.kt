package dev.tlong.biodex.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The app's **first real migration** (ARCHITECTURE.md 9, R21), and the first time the "no
 * destructive migration, ever" rule is exercised on a database that holds a life list.
 *
 * What it does: relaxes `captures.photoUri` and `captures.thumbPath` from `NOT NULL` to
 * nullable, so a plant can register without a photograph of the user's own (M41).
 *
 * **What it deliberately does not do: touch a single row.** The user's dex already has plant
 * captures with a photo, a thumbnail and a live persistable grant. Nulling them here would be
 * a data loss nobody asked for, and releasing their grants would need the content resolver,
 * which a Room migration must not reach for. So M41 applies to captures made from this release
 * onward and every existing capture is left exactly as it was — the cost is a mixed model,
 * some plant tiles showing the user's own thumbnail and later ones the reference image, which
 * the tile code handles because `thumbPath == null` is already its branch.
 *
 * SQLite cannot `ALTER COLUMN`, so relaxing a constraint is the four-step table recreate below.
 * The `CREATE TABLE` and the index are copied verbatim from Room's own exported `2.json`, which
 * is what makes Room's identity check pass — a hand-typed near-miss is the classic way this
 * fails, and it fails at the user's next launch rather than here.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `captures_new` (" +
                "`id` TEXT NOT NULL, " +
                "`speciesId` TEXT NOT NULL, " +
                "`photoUri` TEXT, " +
                "`thumbPath` TEXT, " +
                "`localCopyPath` TEXT, " +
                "`takenAt` INTEGER NOT NULL, " +
                "`lat` REAL, " +
                "`lng` REAL, " +
                "`locationLabel` TEXT, " +
                "`note` TEXT, " +
                "`createdAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`speciesId`) REFERENCES `species`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "INSERT INTO `captures_new` (" +
                "`id`, `speciesId`, `photoUri`, `thumbPath`, `localCopyPath`, " +
                "`takenAt`, `lat`, `lng`, `locationLabel`, `note`, `createdAt`) " +
                "SELECT `id`, `speciesId`, `photoUri`, `thumbPath`, `localCopyPath`, " +
                "`takenAt`, `lat`, `lng`, `locationLabel`, `note`, `createdAt` FROM `captures`",
        )
        db.execSQL("DROP TABLE `captures`")
        db.execSQL("ALTER TABLE `captures_new` RENAME TO `captures`")
        // Dropped with the old table, so it has to be recreated by hand — and a missing index
        // is invisible until the detail screen gets slow years later.
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_captures_speciesId` ON `captures` (`speciesId`)")
    }
}

/**
 * D34's range maps: three columns on `regions` for the shared map outline and its grid, and
 * one on `species` for the cells that species shades.
 *
 * Every one is an `ADD COLUMN`, which SQLite does support — so unlike [MIGRATION_1_2] there
 * is no table recreate here and no chance of a hand-typed `CREATE TABLE` drifting from
 * Room's. The two rules that matter are that a `NOT NULL` column added to a table that has
 * rows needs a `DEFAULT`, and that the default must match the `@ColumnInfo(defaultValue = …)`
 * on the entity exactly — otherwise Room's identity check fails at the user's next launch
 * rather than here.
 *
 * No row is touched. An existing install lands on this schema with no outline and no cells,
 * which every screen reads as "no map"; the catalogue reconciler then fills both in from the
 * asset, which is what the `catalogueVersion` bump to 4 is for.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `regions` ADD COLUMN `landMask` TEXT")
        db.execSQL("ALTER TABLE `regions` ADD COLUMN `rangeGridWidth` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `regions` ADD COLUMN `rangeGridHeight` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `species` ADD COLUMN `rangeCells` TEXT NOT NULL DEFAULT '[]'")
    }
}

/**
 * The `CREATE TABLE` the migration produces, exposed so a JVM test can compare it against
 * Room's exported schema for version 2 without a device.
 *
 * That comparison is the cheap half of R21's mitigation. The migration itself can only be run
 * by `MigrationTestHelper`, which is an instrumented test and needs a phone; the drift that
 * actually bites — a column type or an ordering that no longer matches what Room expects — is
 * catchable off-device by reading `app/schemas/…/2.json` and checking the string.
 */
const val CAPTURES_V2_CREATE_SQL =
    "CREATE TABLE IF NOT EXISTS `\${TABLE_NAME}` (`id` TEXT NOT NULL, `speciesId` TEXT NOT NULL, " +
        "`photoUri` TEXT, `thumbPath` TEXT, `localCopyPath` TEXT, `takenAt` INTEGER NOT NULL, " +
        "`lat` REAL, `lng` REAL, `locationLabel` TEXT, `note` TEXT, " +
        "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`speciesId`) REFERENCES " +
        "`species`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"

/**
 * D36's lineage: five nullable columns on `species` holding the GBIF path — kingdom, phylum,
 * class, order, family — that Nearest Five measures hops over.
 *
 * All five are `ADD COLUMN` and all five are nullable, so unlike [MIGRATION_2_3] there is
 * not even a `DEFAULT` to keep in step with the entity: SQLite fills an added nullable
 * column with NULL and Room's `@ColumnInfo` carries no default to disagree with. No row is
 * touched.
 *
 * An existing install lands here with every lineage null, which every screen reads as "not
 * classified", and the catalogue reconciler then fills the curated species in from the asset
 * — which is what the `catalogueVersion` bump to 5 is for. A species the user added
 * themselves stays null until its own backfill, and shows no neighbours rather than a wrong
 * distance.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `species` ADD COLUMN `lineageKingdom` TEXT")
        db.execSQL("ALTER TABLE `species` ADD COLUMN `lineagePhylum` TEXT")
        db.execSQL("ALTER TABLE `species` ADD COLUMN `lineageClass` TEXT")
        db.execSQL("ALTER TABLE `species` ADD COLUMN `lineageOrder` TEXT")
        db.execSQL("ALTER TABLE `species` ADD COLUMN `lineageFamily` TEXT")
    }
}

/**
 * M46's picture preference: one `NOT NULL DEFAULT 0` column on `entries`, the same shape as
 * [MIGRATION_2_3]'s counters, with the same rule — the `DEFAULT` here and the
 * `@ColumnInfo(defaultValue = "0")` on [EntryEntity] must agree to the character, or Room's
 * identity check fails at the user's next launch. `MigrationSchemaTest` compares the two.
 *
 * No row is touched. Every caught species lands preferring the reference picture, which is
 * what the grid has drawn since D39.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `preferOwnPhoto` INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * D59: plants leave the app, and every plant row leaves the database with them — the
 * curated 80 and any species the user added under that kingdom, with their entries, captures
 * and ecosystem links. The owner asked for exactly this ("including any entries for them
 * that I have added"), which is the one reason a migration here deletes rows at all.
 *
 * Why a migration and not the catalogue reconciler: the reconciler keeps a caught species
 * whatever the asset says (3.3), it never names a user-added one, and it runs *after* the
 * first reads. `Kingdom.PLANT` is gone from the enum, and `Kingdom.fromWireName` maps an
 * unknown value to `ANIMAL`, so a surviving `plant` row would render as animal `#2001`. A
 * migration runs at open, before any query maps a row, which closes that door.
 *
 * Foreign keys are off while Room migrates (it turns them on in `onOpen`, afterwards), so
 * `ON DELETE CASCADE` does nothing here and the dependents are deleted by hand, children
 * first. The statements live in [PURGE_PLANTS_SQL] so a dry run against a copy of the
 * database can execute exactly what the phone will. The schema is unchanged: `6.json` is
 * `5.json` at a new version.
 */
val PURGE_PLANTS_SQL: List<String> = listOf(
    "DELETE FROM `captures` WHERE `speciesId` IN (SELECT `id` FROM `species` WHERE `kingdom` = 'plant')",
    "DELETE FROM `entries` WHERE `speciesId` IN (SELECT `id` FROM `species` WHERE `kingdom` = 'plant')",
    "DELETE FROM `species_ecosystems` WHERE `speciesId` IN (SELECT `id` FROM `species` WHERE `kingdom` = 'plant')",
    "DELETE FROM `species` WHERE `kingdom` = 'plant'",
)

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        PURGE_PLANTS_SQL.forEach(db::execSQL)
    }
}

/**
 * D75. No schema change: every existing entry's caught date moves from the day its first photo
 * was registered to the day its earliest photo was taken.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(SYNC_CAUGHT_AT_SQL)
    }
}

/**
 * D80: whether a sighting was in the wild. `NOT NULL DEFAULT 1` here and
 * `@ColumnInfo(defaultValue = "1")` on [CaptureEntity] must agree, as in [MIGRATION_4_5]; every
 * sighting already recorded lands wild, which is what nearly all of them were.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `captures` ADD COLUMN `wild` INTEGER NOT NULL DEFAULT 1")
    }
}

/**
 * D95: a region becomes a filter over one set of species. Every existing row is listed in its
 * own region under its own number, so each dex reads exactly as before.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `species_regions` (`speciesId` TEXT NOT NULL, " +
                "`regionId` TEXT NOT NULL, `dexNumber` INTEGER NOT NULL, " +
                "PRIMARY KEY(`speciesId`, `regionId`), FOREIGN KEY(`speciesId`) " +
                "REFERENCES `species`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_species_regions_regionId` ON `species_regions` (`regionId`)",
        )
        db.execSQL(
            "INSERT INTO `species_regions` (`speciesId`, `regionId`, `dexNumber`) " +
                "SELECT `id`, `regionId`, `dexNumber` FROM `species`",
        )
    }
}

/**
 * D96: `(regionId, dexNumber)` on `species` stops being unique. A catalogue rename is a new row
 * that takes the number its old row still holds until the import merges the old one away, and
 * a unique index made Room's upsert skip the new row. Since D95 the number a dex shows comes
 * from `species_regions`, so the index guarded nothing.
 */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS `index_species_regionId_dexNumber`")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_species_regionId_dexNumber` ON `species` (`regionId`, `dexNumber`)",
        )
    }
}

/**
 * D104: v11 added a `species_links` table for the owner's own links (D103), and v12 takes it
 * away again. A database still on v10 never had it, so its step to v12 changes nothing.
 */
val MIGRATION_10_12 = object : Migration(10, 12) {
    override fun migrate(db: SupportSQLiteDatabase) = Unit
}

val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS `species_links`")
    }
}

/** D108. Existing species get their field marks on catalogue import, and old sightings stay untagged. */
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE species ADD COLUMN sexingHint TEXT")
        db.execSQL("ALTER TABLE captures ADD COLUMN sex TEXT")
    }
}

/** D111. Existing captures have no recorded insect stage. */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE captures ADD COLUMN insectStage TEXT")
    }
}

/** D112. Previously saved sightings have no rating. */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE captures ADD COLUMN ratingHalfStars INTEGER")
    }
}

/** D119. Existing photos keep their original composition. */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE captures ADD COLUMN framing TEXT")
    }
}

/** D125. Only the owner awards Shiny. */
val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE captures ADD COLUMN shiny INTEGER NOT NULL DEFAULT 0")
    }
}

/** D128. Switch eligible sketch covers to the highest-rated linked photo once. */
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            UPDATE entries
            SET preferOwnPhoto = 1
            WHERE preferOwnPhoto = 0 AND favoriteCaptureId IS NULL AND EXISTS (
                SELECT 1 FROM captures
                WHERE captures.speciesId = entries.speciesId
                  AND photoUri IS NOT NULL AND thumbPath IS NOT NULL
                  AND ratingHalfStars BETWEEN 5 AND 6
            )
            """.trimIndent(),
        )
    }
}

/** D128. A legacy favorite on a Sketch entry is dormant. Clear it to enable automatic ranking. */
val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            UPDATE entries
            SET preferOwnPhoto = 1, favoriteCaptureId = NULL
            WHERE preferOwnPhoto = 0 AND EXISTS (
                SELECT 1 FROM captures
                WHERE captures.speciesId = entries.speciesId
                  AND photoUri IS NOT NULL AND thumbPath IS NOT NULL
                  AND ratingHalfStars BETWEEN 4 AND 6
            )
            """.trimIndent(),
        )
    }
}
