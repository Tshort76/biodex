package dev.tlong.biodex.data.repo

import dev.tlong.biodex.data.db.SpeciesRegionEntity
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.db.EcosystemEntity
import dev.tlong.biodex.data.db.EntryEntity
import dev.tlong.biodex.data.db.SpeciesEntity
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.LookupFields
import dev.tlong.biodex.domain.SpeciesField
import dev.tlong.biodex.domain.SpeciesFields
import dev.tlong.biodex.domain.SpeciesSource
import dev.tlong.biodex.domain.SpeciesUse
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.domain.UserSpeciesRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The user-added write path against **real Room**. The JVM suite pins every decision against an
 * in-memory fake; this runs the two claims that are about SQL rather than about logic — that
 * `MAX(dexNumber)` allocates U-numbers correctly beside a curated catalogue, and that replacing
 * one user species' ecosystem memberships leaves every other species' rows alone.
 *
 * First run on a real device at slice 9, on a Pixel 7 Pro (API 37).
 */
@RunWith(AndroidJUnit4::class)
class UserSpeciesRoomTest {

    private val queryScope = CoroutineScope(Dispatchers.IO)
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomUserSpeciesStore

    @Before
    fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).build()
        repository = RoomUserSpeciesStore(db)
        db.ecosystemDao().upsertAll(
            listOf(
                EcosystemEntity("coastal-rainforest", "pacific", "Coastal Rainforest", 1),
                EcosystemEntity("riparian-wetland", "pacific", "Riparian & Wetland", 4),
                EcosystemEntity("urban-suburban", "pacific", "Urban & Suburban", 7),
            ),
        )
        db.speciesDao().upsert(
            SpeciesEntity(
                id = "western-screech-owl",
                regionId = "pacific",
                dexNumber = 21,
                source = SpeciesSource.CURATED,
                commonName = "Western Screech-Owl",
                taxClass = TaxClass.BIRD,
                silhouetteRes = "sil_bird",
            ),
        )
        db.speciesRegionDao().insertIfAbsent(SpeciesRegionEntity("western-screech-owl", "pacific", 21))
    }

    @After
    fun close() {
        queryScope.cancel()
        db.close()
    }

    private fun record(id: String, dexNumber: Int, fields: SpeciesFields, pending: Boolean = false) =
        UserSpeciesRecord(
            id = id,
            regionId = "pacific",
            dexNumber = dexNumber,
            detailsPending = pending,
            fields = fields,
        )

    @Test fun mergeMovesSightingsBeforeRemovingTheCustomCard() = runBlocking {
        repository.upsertUserSpecies(record("user-1", 9001, SpeciesFields(commonName = "Owl")), emptyList())
        val into = "western-screech-owl"
        db.entryDao().upsert(dev.tlong.biodex.data.db.EntryEntity("user-1", 1))
        db.entryDao().upsert(dev.tlong.biodex.data.db.EntryEntity(into, 2))
        db.captureDao().insert(dev.tlong.biodex.data.db.CaptureEntity("c", "user-1", takenAt = 1, createdAt = 1))
        assertTrue(dev.tlong.biodex.data.catalogue.mergeDuplicate(db, "user-1", into))
        assertEquals(into, db.captureDao().captureOnce("c")?.speciesId)
        assertEquals(1L, db.entryDao().entryOnce(into)?.caughtAt)
        assertNull(db.speciesDao().speciesOnceById("user-1"))
    }

    @Test
    fun userNumbersIgnoreTheCuratedCatalogue() = runBlocking {
        assertNull(repository.maxUserDexNumber())

        repository.upsertUserSpecies(
            record("user-1", 9001, SpeciesFields(commonName = "Varied Thrush")),
            listOf("coastal-rainforest"),
        )

        assertEquals(9001, repository.maxUserDexNumber())
    }

    @Test
    fun aUserSpeciesReadsBackWithItsEcosystemsAndTrailsTheCatalogue() = runBlocking {
        repository.upsertUserSpecies(
            record(
                "user-1",
                9001,
                SpeciesFields(
                    commonName = "Varied Thrush",
                    scientificName = "Ixoreus naevius",
                    taxClass = TaxClass.BIRD,
                ),
            ),
            listOf("coastal-rainforest", "urban-suburban"),
        )

        val summaries = DexRepository(db, queryScope).speciesSummaries().first()
        assertEquals(listOf("western-screech-owl", "user-1"), summaries.map { it.id })
        val added = summaries.last()
        assertEquals("user-1", added.id)
        assertEquals("U01", added.displayNumber)
        assertEquals(SpeciesSource.USER, added.source)
        assertEquals(setOf("coastal-rainforest", "urban-suburban"), added.ecosystemIds.toSet())
    }

    @Test
    fun aUserSpeciesIsCountedInTheMeter() = runBlocking {
        repository.upsertUserSpecies(
            record("user-1", 9001, SpeciesFields(commonName = "Varied Thrush")),
            listOf("coastal-rainforest"),
        )

        // Add a sighting for the thrush. The owl stays uncaught.
        db.entryDao().upsert(EntryEntity("user-1", caughtAt = 1_700_000_000_000L))

        val progress = DexRepository(db, queryScope).dexProgress().first()

        // M02/D29: the user's thrush joins the curated owl on both sides of the fraction,
        // so one curated bird plus one of the user's own reads 1/2 with one of them theirs.
        assertEquals(2, progress.totalSpecies)
        assertEquals(1, progress.caughtCount)
        assertEquals(1, progress.userAddedCount)
        assertEquals(2, progress.animals.total)
        assertEquals(1, progress.animals.userAdded)
    }

    @Test
    fun replacingOneSpeciesMembershipsLeavesOthersAlone() = runBlocking {
        repository.upsertUserSpecies(
            record("user-1", 9001, SpeciesFields(commonName = "One")),
            listOf("coastal-rainforest"),
        )
        repository.upsertUserSpecies(
            record("user-2", 9002, SpeciesFields(commonName = "Two")),
            listOf("urban-suburban"),
        )

        repository.upsertUserSpecies(
            record("user-1", 9001, SpeciesFields(commonName = "One")),
            listOf("urban-suburban"),
        )

        val memberships = db.ecosystemDao().membershipsOnce("pacific")
        assertEquals(
            setOf("user-1" to "urban-suburban", "user-2" to "urban-suburban"),
            memberships.map { it.speciesId to it.ecosystemId }.toSet(),
        )
    }

    @Test
    fun aNullEcosystemListLeavesTheUsersPickAlone() = runBlocking {
        repository.upsertUserSpecies(
            record("user-1", 9001, SpeciesFields(commonName = "One"), pending = true),
            listOf("coastal-rainforest"),
        )

        val stored = repository.userSpecies("user-1")!!
        repository.upsertUserSpecies(
            stored.copy(fields = stored.fields.copy(scientificName = "Ixoreus naevius")),
            ecosystemIds = null,
        )

        assertEquals(
            listOf("coastal-rainforest"),
            db.ecosystemDao().membershipsOnce("pacific")
                .filter { it.speciesId == "user-1" }
                .map { it.ecosystemId },
        )
    }

    @Test
    fun backfillRoundTripsThroughRoomAndKeepsTheUsersEdit() = runBlocking {
        val registrar = AddSpeciesRegistrar(
            store = repository,
            newSpeciesId = { "user-1" },
        )
        repository.upsertUserSpecies(
            record("user-1", 9001, SpeciesFields(commonName = "Varied Thrush"), pending = true),
            emptyList(),
        )

        registrar.backfill(
            speciesId = "user-1",
            lookup = LookupFields(scientificName = "Ixoreus naevius", taxClass = TaxClass.BIRD),
            edits = AddSpeciesRegistrar.FieldEdits(
                values = SpeciesFields(commonName = "Varied Thrush", habitatText = "Behind the shed."),
                fields = listOf(SpeciesField.HABITAT_TEXT),
            ),
        )
        registrar.backfill(
            speciesId = "user-1",
            lookup = LookupFields(
                scientificName = "Ixoreus naevius",
                taxClass = TaxClass.BIRD,
                habitatText = "Moist coniferous forest.",
                description = "A thrush of the Pacific slope.",
            ),
        )

        val stored = repository.userSpecies("user-1")!!
        // The `userEditedFields` JSON converter survives the round trip, which is the only
        // reason M21 can hold across sessions at all.
        assertTrue(SpeciesField.HABITAT_TEXT in stored.userEditedFields)
        assertEquals("Behind the shed.", stored.fields.habitatText)
        assertEquals("A thrush of the Pacific slope.", stored.fields.description)
        assertFalse(stored.detailsPending)
    }

    /**
     * The regression test for the mapper bug slice 12 was handed: `toEntity` used to default
     * every uses column and derive the kingdom from the class, so a second write of a
     * user-added species silently emptied its uses. Nothing failed when it happened — the
     * row simply came back without them — which is why this walks a real save, a real read
     * and a real re-save rather than checking one mapper in isolation.
     */
    @Test
    fun aFungusSurvivesBeingWrittenReadAndWrittenAgain() = runBlocking {
        val agaric = SpeciesFields(
            commonName = "Fly Agaric",
            scientificName = "Amanita muscaria",
            kingdom = Kingdom.FUNGUS,
            taxClass = TaxClass.MUSHROOM,
            uses = setOf(SpeciesUse.EDIBLE),
            usesNote = "Under birches. Caution: hallucinogenic and toxic raw.",
        )
        repository.upsertUserSpecies(record("user-1", 9001, agaric), listOf("coastal-rainforest"))

        val readBack = repository.userSpecies("user-1")!!
        assertEquals(Kingdom.FUNGUS, readBack.fields.kingdom)
        assertEquals(setOf(SpeciesUse.EDIBLE), readBack.fields.uses)

        // The re-upsert is the one that used to lose everything.
        repository.upsertUserSpecies(readBack, null)

        val again = repository.userSpecies("user-1")!!
        assertEquals(Kingdom.FUNGUS, again.fields.kingdom)
        assertEquals(TaxClass.MUSHROOM, again.fields.taxClass)
        assertEquals(setOf(SpeciesUse.EDIBLE), again.fields.uses)
        assertEquals(agaric.usesNote, again.fields.usesNote)
        assertEquals("sil_mushroom", again.fields.silhouetteRes)
    }

    /**
     * D59, through a real database: a user-added species carries no use and no note, whatever
     * the caller handed the registrar — the one door into the store clears both.
     */
    @Test
    fun aUserAddedSpeciesCarriesNoUseAndNoNote() = runBlocking {
        val agaric = SpeciesFields(
            commonName = "Fly Agaric",
            scientificName = "Amanita muscaria",
            kingdom = Kingdom.FUNGUS,
            taxClass = TaxClass.MUSHROOM,
            uses = setOf(SpeciesUse.EDIBLE),
            usesNote = "Caution: hallucinogenic and toxic raw.",
        )
        val registrar = AddSpeciesRegistrar(
            store = repository,
            newSpeciesId = { "user-1" },
        )

        registrar.create(agaric, emptyList())

        val stored = repository.userSpecies("user-1")!!
        assertTrue(stored.fields.uses.isEmpty())
        assertNull(stored.fields.usesNote)
    }

    @Test
    fun aCuratedSpeciesIsNotReachableAsAUserSpecies() = runBlocking {
        assertNull(repository.userSpecies("western-screech-owl"))
    }

    @Test
    fun addingASpeciesPutsItInTheDexUncaught() = runBlocking {
        // D69: adding is not a catch. The species row exists; no capture and no entry do.
        AddSpeciesRegistrar(store = repository, newSpeciesId = { "user-1" })
            .create(SpeciesFields(commonName = "Pacific Wren"), emptyList())

        assertEquals("Pacific Wren", repository.userSpecies("user-1")!!.fields.commonName)
        assertEquals(0, db.captureDao().countForSpecies("user-1"))
        assertNull(db.entryDao().observeEntry("user-1").first())
    }
}
