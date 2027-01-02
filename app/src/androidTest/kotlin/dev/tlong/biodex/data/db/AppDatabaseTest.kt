package dev.tlong.biodex.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.TaxClass
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The two things a JVM cannot honestly fake (ARCHITECTURE.md section 8): that the schema
 * actually builds, and that Room's DAO round-trips and cascades behave as 3.1 claims.
 *
 * First run on a real device at slice 9, on a Pixel 7 Pro (API 37).
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {

    private lateinit var db: AppDatabase

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).build()
    }

    @After
    fun close() = db.close()

    @Test
    fun oldSightingsStartUnmarked() {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TEMP TABLE captures (id TEXT PRIMARY KEY, ratingHalfStars INTEGER)")
        sql.execSQL("INSERT INTO captures VALUES ('old', 6)")
        MIGRATION_16_17.migrate(sql)
        sql.query("SELECT ratingHalfStars, shiny FROM captures").use {
            assertTrue(it.moveToFirst())
            assertEquals(6, it.getInt(0))
            assertEquals(0, it.getInt(1))
        }
    }

    @Test
    fun migratingExistingPhotosKeepsTheirOriginalFraming() {
        val sql = db.openHelper.writableDatabase
        // Shadow the current table on this connection with the old photo columns.
        sql.execSQL("CREATE TEMP TABLE captures (id TEXT PRIMARY KEY, photoUri TEXT, thumbPath TEXT)")
        sql.execSQL("INSERT INTO captures VALUES ('old', 'content://original', 'thumbnails/old.jpg')")
        MIGRATION_15_16.migrate(sql)
        sql.query("SELECT photoUri, thumbPath, framing FROM captures WHERE id = 'old'").use {
            assertTrue(it.moveToFirst())
            assertEquals("content://original", it.getString(0))
            assertEquals("thumbnails/old.jpg", it.getString(1))
            assertTrue(it.isNull(2))
        }
    }

    private fun species(id: String, dexNumber: Int, source: SpeciesSource = SpeciesSource.CURATED) =
        SpeciesEntity(
            id = id,
            regionId = "pacific",
            dexNumber = dexNumber,
            source = source,
            commonName = id,
            scientificName = "Genus $id",
            taxClass = TaxClass.BIRD,
            silhouetteRes = "sil_bird",
            userEditedFields = if (source == SpeciesSource.USER) listOf("habitatText") else emptyList(),
        )

    private fun capture(id: String, speciesId: String, createdAt: Long) = CaptureEntity(
        id = id,
        speciesId = speciesId,
        photoUri = "content://media/external/images/media/$id",
        thumbPath = "thumbnails/$id.jpg",
        takenAt = createdAt,
        createdAt = createdAt,
    )

    @Test
    fun speciesRoundTripsThroughEveryConverter() = runBlocking {
        val row = species("user-1", 1001, SpeciesSource.USER).copy(
            taxClass = TaxClass.OTHER_INVERTEBRATE,
            detailsPending = true,
            userEditedFields = listOf("habitatText", "infoUrl"),
        )
        db.speciesDao().upsert(row)

        val read = db.speciesDao().observeSpeciesById("user-1").first()
        assertEquals(row, read)
    }

    @Test
    fun speciesAreOrderedByDexNumberSoUserAddedTrailTheCatalogue() = runBlocking {
        db.speciesDao().upsertAll(
            listOf(
                species("user-1", 1001, SpeciesSource.USER),
                species("owl", 21),
                species("heron", 3),
            ),
        )

        val ids = db.speciesDao().observeAllSpecies().first().map { it.id }
        assertEquals(listOf("heron", "owl", "user-1"), ids)
    }

    @Test
    fun entryStatusReportsCaptureCountAndTheFavoriteThumbnail() = runBlocking {
        db.speciesDao().upsert(species("heron", 3))
        db.captureDao().insert(capture("c1", "heron", createdAt = 100))
        db.captureDao().insert(capture("c2", "heron", createdAt = 200))
        db.entryDao().upsert(EntryEntity("heron", caughtAt = 100))

        db.captureDao().setShiny("c2", true)
        assertEquals(1, db.entryDao().observeEntryStatuses().first().single().shinyCount)
        db.captureDao().clearReference("c2")
        assertEquals(1, db.entryDao().observeEntryStatuses().first().single().shinyCount)
        db.captureDao().setShiny("c2", false)
        assertEquals(0, db.entryDao().observeEntryStatuses().first().single().shinyCount)
        db.captureDao().deleteById("c2")
        db.captureDao().insert(capture("c2", "heron", createdAt = 200))
        val firstStatus = db.entryDao().observeEntryStatuses().first().single()
        assertEquals(2, firstStatus.captureCount)
        // No favorite set yet: falls back to the earliest capture (S04's "defaults to first").
        assertEquals("thumbnails/c1.jpg", firstStatus.thumbPath)

        db.captureDao().setRating("c1", 6)
        db.captureDao().setRating("c2", 3)
        db.captureDao().setShiny("c2", true)
        db.entryDao().setCover("heron", true, "c2")
        val favoriteStatus = db.entryDao().observeEntryStatuses().first().single()
        assertEquals("thumbnails/c2.jpg", favoriteStatus.thumbPath)
        assertTrue(favoriteStatus.coverShiny)
        assertEquals(3, favoriteStatus.coverRatingHalfStars)
        assertEquals(6, favoriteStatus.bestRatingHalfStars)
    }

    @Test
    fun deletingASpeciesCascadesToItsEntryCapturesAndEcosystemLinks() = runBlocking {
        db.ecosystemDao().upsertAll(
            listOf(EcosystemEntity("riparian-wetland", "pacific", "Riparian & Wetland", 4)),
        )
        db.speciesDao().upsert(species("heron", 3))
        db.ecosystemDao().upsertMemberships(
            listOf(SpeciesEcosystemCrossRef("heron", "riparian-wetland")),
        )
        db.captureDao().insert(capture("c1", "heron", createdAt = 100))
        db.entryDao().upsert(EntryEntity("heron", caughtAt = 100))

        db.speciesDao().deleteByIds(listOf("heron"))

        assertNull(db.entryDao().entryOnce("heron"))
        assertEquals(0, db.captureDao().countForSpecies("heron"))
        assertTrue(db.ecosystemDao().membershipsOnce("pacific").isEmpty())
    }

    @Test
    fun deletingACaptureLeavesTheEntryCaught() = runBlocking {
        // S07's mechanism: the entry survives until its last capture goes, and reverting
        // an entry is an explicit app-level decision, not a database side effect.
        db.speciesDao().upsert(species("heron", 3))
        db.captureDao().insert(capture("c1", "heron", createdAt = 100))
        db.captureDao().insert(capture("c2", "heron", createdAt = 200))
        db.entryDao().upsert(EntryEntity("heron", caughtAt = 100, favoriteCaptureId = "c2"))

        db.captureDao().deleteById("c2")

        assertNotNull(db.entryDao().entryOnce("heron"))
        assertEquals(1, db.captureDao().countForSpecies("heron"))
        // favoriteCaptureId carries no foreign key (an entries/captures cycle), so it now
        // dangles: slice 5 must null it when deleting the favorite capture.
        assertEquals("c2", db.entryDao().entryOnce("heron")?.favoriteCaptureId)
    }

    @Test
    fun membershipsAreScopedToTheirRegion() = runBlocking {
        db.ecosystemDao().upsertAll(
            listOf(
                EcosystemEntity("riparian-wetland", "pacific", "Riparian & Wetland", 4),
                EcosystemEntity("piedmont", "eastern", "Piedmont", 1),
            ),
        )
        db.speciesDao().upsertAll(
            listOf(species("heron", 3), species("cardinal", 3).copy(regionId = "eastern")),
        )
        db.ecosystemDao().upsertMemberships(
            listOf(
                SpeciesEcosystemCrossRef("heron", "riparian-wetland"),
                SpeciesEcosystemCrossRef("cardinal", "piedmont"),
            ),
        )

        assertEquals(listOf("heron"), db.ecosystemDao().membershipsOnce("pacific").map { it.speciesId })
    }

    @Test
    fun metaStoresAndReadsBackTheCatalogueVersion() = runBlocking {
        db.metaDao().put(MetaEntity(MetaEntity.KEY_CATALOGUE_VERSION, "7"))
        assertEquals("7", db.metaDao().value(MetaEntity.KEY_CATALOGUE_VERSION))

        db.metaDao().put(MetaEntity(MetaEntity.KEY_CATALOGUE_VERSION, "8"))
        assertEquals("8", db.metaDao().value(MetaEntity.KEY_CATALOGUE_VERSION))
        assertNull(db.metaDao().value("never-written"))
    }

    @Test
    fun theNextUserDexNumberIsDerivedFromTheHighestExistingOne() = runBlocking {
        assertNull(db.speciesDao().maxUserDexNumber())

        db.speciesDao().upsertAll(
            listOf(
                species("heron", 3),
                species("user-1", 1001, SpeciesSource.USER),
                species("user-2", 1002, SpeciesSource.USER).copy(regionId = "argentina"),
            ),
        )

        assertEquals(1002, db.speciesDao().maxUserDexNumber())
    }

    // -----------------------------------------------------------------------
    // The BioDex schema delta (11.1), against real SQLite: the enum and list converters
    // are the part a JVM test cannot honestly fake.
    // -----------------------------------------------------------------------

    @Test
    fun fungusRoundTripsKingdomUsesAndNoteThroughSqlite() = runBlocking {
        val agaric = species("agaric", 4007).copy(
            taxClass = TaxClass.MUSHROOM,
            kingdom = Kingdom.FUNGUS,
            uses = listOf("edible"),
            usesNote = "Under birches. Caution: hallucinogenic and toxic raw.",
        )
        db.speciesDao().upsertAll(listOf(species("heron", 3), agaric))

        val stored = db.speciesDao().speciesOnceById("agaric")!!
        assertEquals(Kingdom.FUNGUS, stored.kingdom)
        assertEquals(listOf("edible"), stored.uses)
        assertEquals("Under birches. Caution: hallucinogenic and toxic raw.", stored.usesNote)

        // One sortable column still orders the whole grid: animals, then fungi.
        assertEquals(
            listOf("heron", "agaric"),
            db.speciesDao().allSpeciesOnce().map { it.id },
        )

        // The enum stores its wire name, so a row read raw matches the asset's vocabulary.
        assertEquals(Kingdom.ANIMAL, db.speciesDao().speciesOnceById("heron")!!.kingdom)
    }

    @Test
    fun regionsTableGivesTheHeaderANameRatherThanAnId() = runBlocking {
        db.regionDao().upsertAll(listOf(RegionEntity("pacific", "Pacific USA", 0)))

        assertEquals("Pacific USA", db.regionDao().observeRegion("pacific").first()!!.name)
        assertNull(db.regionDao().observeRegion("atlantic").first())
    }
}
