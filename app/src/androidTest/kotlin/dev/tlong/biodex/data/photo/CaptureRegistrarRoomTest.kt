package dev.tlong.biodex.data.photo

import dev.tlong.biodex.domain.CoverChoice
import dev.tlong.biodex.domain.PhotoFraming
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tlong.biodex.data.backup.ImportPlan
import dev.tlong.biodex.data.backup.ImportReport
import dev.tlong.biodex.data.backup.PlannedCapture
import dev.tlong.biodex.data.backup.RoomBackupStore
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.db.SpeciesEntity
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.SightingSex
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
 * The same invariants `CaptureRegistrarTest` pins in the JVM suite, run once against **real
 * Room** — because the fake store reproduces the DAO's favorite-then-earliest fallback by
 * hand, and a claim about SQL is only worth what SQL says.
 *
 * The gateway is still faked: this is about the transactions, not about the gallery.
 */
@RunWith(AndroidJUnit4::class)
class CaptureRegistrarRoomTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: RoomCaptureStore
    private lateinit var photos: FakeGateway
    private lateinit var registrar: CaptureRegistrar
    private var ids = 0
    private var clock = 1_000L

    @Before
    fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).build()
        repository = RoomCaptureStore(db)
        photos = FakeGateway()
        registrar = CaptureRegistrar(
            store = repository,
            photos = photos,
            newCaptureId = { "cap-${++ids}" },
            now = { clock },
        )
        db.speciesDao().upsertAll(
            listOf(speciesRow("western-screech-owl", 21), speciesRow("great-blue-heron", 3)),
        )
    }

    @After
    fun close() = db.close()

    private fun speciesRow(id: String, dexNumber: Int) = SpeciesEntity(
        id = id,
        regionId = "pacific",
        dexNumber = dexNumber,
        source = SpeciesSource.CURATED,
        commonName = id,
        scientificName = null,
        taxClass = TaxClass.BIRD,
        silhouetteRes = "sil_bird",
    )

    @Test
    fun gallerySpansSpeciesAndDropsUnlinkedPhotos() = runBlocking {
        val owl = registrar.register("western-screech-owl", "content://1") as CaptureRegistrar.RegisterResult.Registered
        val heron = registrar.register("great-blue-heron", "content://2") as CaptureRegistrar.RegisterResult.Registered
        val dao = db.captureDao()
        dao.upsert(dao.captureOnce(owl.captureId)!!.copy(takenAt = 1))
        dao.upsert(dao.captureOnce(heron.captureId)!!.copy(takenAt = 2))
        assertEquals(listOf(heron.captureId, owl.captureId), dao.observePhotos().first().map { it.id })
        registrar.unlinkPhoto(heron.captureId)
        assertEquals(owl.captureId, dao.observePhotos().first().single().id)
    }

    @Test
    fun unlinkKeepsHistoryButExcludesThePhotoFromBestRating() = runBlocking {
        val result = registrar.register(
            "western-screech-owl", "content://1", metadata = SightingMetadata(rating = PhotoRating.from(6)),
        ) as CaptureRegistrar.RegisterResult.Registered
        val framing = PhotoFraming(.5f, .4f, 2f)
        repository.setFraming(result.captureId, framing)
        assertEquals(framing.encode(), db.entryDao().observeEntryStatuses().first().single().coverFraming)
        registrar.unlinkPhoto(result.captureId)
        assertNull(db.captureDao().captureOnce(result.captureId)?.framing)
        assertEquals(6, db.captureDao().captureOnce(result.captureId)?.ratingHalfStars)
        assertNull(db.entryDao().observeEntryStatuses().first().single().bestRatingHalfStars)
    }

    @Test
    fun editSexOnAnAnimalSightingWithoutACatalogueHint() = runBlocking {
        val owl = "western-screech-owl"
        val first = registrar.register(owl, "content://photos/1") as CaptureRegistrar.RegisterResult.Registered
        val second = registrar.register(owl, "content://photos/2") as CaptureRegistrar.RegisterResult.Registered

        repository.setCaptureSex(first.captureId, SightingSex.MALE)
        assertEquals("MALE", db.captureDao().captureOnce(first.captureId)?.sex)
        assertNull(db.captureDao().captureOnce(second.captureId)?.sex)

        repository.setCaptureSex(first.captureId, SightingSex.FEMALE)
        assertEquals("FEMALE", db.captureDao().captureOnce(first.captureId)?.sex)

        repository.setCaptureSex(first.captureId, SightingSex.PAIR)
        val paired = db.entryDao().observeEntryStatuses().first().single()
        assertTrue(paired.maleRecorded && paired.femaleRecorded)

        repository.setCaptureSex(first.captureId, null)
        val cleared = db.entryDao().observeEntryStatuses().first().single()
        assertTrue(!cleared.maleRecorded && !cleared.femaleRecorded)
        assertNull(db.captureDao().captureOnce(first.captureId)?.sex)
    }

    @Test
    fun restoreChecksTagsAgainstTheDestinationSpecies() = runBlocking {
        val owl = "western-screech-owl"
        val insect = speciesRow("monarch", 22).copy(taxClass = TaxClass.INSECT)
        val fungus = speciesRow("oyster-mushroom", 23).copy(kingdom = Kingdom.FUNGUS, taxClass = TaxClass.MUSHROOM)
        db.speciesDao().upsertAll(listOf(insect, fungus))
        val tags = SightingMetadata(SightingSex.MALE, InsectStage.LARVA)
        val rows = listOf(owl, insect.id, fungus.id).map { id ->
            PlannedCapture(
                Capture(id, id, photo = null, takenAt = 1, createdAt = 1, metadata = tags),
                thumbEntry = null,
                photoEntry = null,
            )
        }
        RoomBackupStore(db).applyImport(
            ImportPlan(emptyList(), emptyMap(), emptyList(), rows, ImportReport()),
        )
        assertNull(db.captureDao().captureOnce(owl)?.insectStage)
        assertEquals("MALE", db.captureDao().captureOnce(owl)?.sex)
        assertEquals("LARVA", db.captureDao().captureOnce(insect.id)?.insectStage)
        assertNull(db.captureDao().captureOnce(fungus.id)?.sex)
        repository.setCaptureSex(fungus.id, SightingSex.FEMALE)
        assertNull(db.captureDao().captureOnce(fungus.id)?.sex)
    }

    @Test
    fun firstRegistrationCreatesTheEntryAndTheGridSeesTheThumbnail() = runBlocking {
        val result = registrar.register(
            "western-screech-owl", "content://photos/1",
            metadata = SightingMetadata(rating = PhotoRating.from(5)),
        ) as CaptureRegistrar.RegisterResult.Registered

        assertTrue(result.isFirst)
        val status = db.entryDao().observeEntryStatuses().first().single()
        assertEquals("western-screech-owl", status.speciesId)
        assertEquals(1, status.captureCount)
        assertEquals(thumbnailRelativePath(result.captureId), status.thumbPath)
        assertTrue(status.preferOwnPhoto)
        registrar.setCover(status.speciesId, CoverChoice.Sketch)
        val sketch = db.entryDao().observeEntryStatuses().first().single()
        assertEquals(status.copy(preferOwnPhoto = false), sketch)
    }

    @Test
    fun framingFollowsTheSelectedThumbnail() = runBlocking {
        val owl = "western-screech-owl"
        val framing = PhotoFraming(.4f, .6f, 3f)
        val best = registrar.register(owl, "content://photos/1",
            metadata = SightingMetadata(rating = PhotoRating.from(6), framing = framing))
            as CaptureRegistrar.RegisterResult.Registered
        val other = registrar.register(owl, "content://photos/2") as CaptureRegistrar.RegisterResult.Registered
        suspend fun cover() = db.entryDao().observeEntryStatuses().first().single()
        assertEquals(framing.encode(), cover().coverFraming)
        registrar.setCover(owl, CoverChoice.Sketch)
        registrar.setCover(owl, CoverChoice.Sighting(other.captureId))
        assertTrue(cover().preferOwnPhoto)
        assertEquals(other.captureId, cover().coverCaptureId)
        assertNull(cover().coverFraming)
        registrar.setCover(owl, CoverChoice.HighestRated)
        assertNull(cover().coverCaptureId)
        assertEquals(framing.encode(), cover().coverFraming)
        repository.setFraming(best.captureId, null)
        assertNull(cover().coverFraming)
    }

    @Test
    fun bestRatingComesFromTheHighestRemainingSighting() = runBlocking {
        val owl = "western-screech-owl"
        val first = registrar.register(owl, "content://photos/1", metadata = SightingMetadata(rating = PhotoRating.from(5)))
            as CaptureRegistrar.RegisterResult.Registered
        registrar.register(owl, "content://photos/2", metadata = SightingMetadata(rating = PhotoRating.from(2)))
        registrar.register(owl, "content://photos/legacy")

        assertEquals(5, db.entryDao().observeEntryStatuses().first().single().bestRatingHalfStars)
        assertEquals(5, db.captureDao().captureOnce(first.captureId)?.ratingHalfStars)

        registrar.deleteCapture(first.captureId)

        val status = db.entryDao().observeEntryStatuses().first().single()
        assertEquals(2, status.bestRatingHalfStars)
        assertEquals(2, status.captureCount)
    }

    @Test
    fun ratingAnExistingPhotoUpdatesItsSpeciesBestWithoutAddingASighting() = runBlocking {
        val owl = "western-screech-owl"
        val existing = registrar.register(owl, "content://photos/legacy")
            as CaptureRegistrar.RegisterResult.Registered
        val second = registrar.register(owl, "content://photos/2", metadata = SightingMetadata(rating = PhotoRating.from(4)))
            as CaptureRegistrar.RegisterResult.Registered
        val original = db.captureDao().captureOnce(existing.captureId)!!

        repository.setCaptureRating(existing.captureId, checkNotNull(PhotoRating.from(5)))

        assertEquals(original.copy(ratingHalfStars = 5), db.captureDao().captureOnce(existing.captureId))
        assertEquals(5, db.entryDao().observeEntryStatuses().first().single().bestRatingHalfStars)

        repository.setCaptureRating(existing.captureId, checkNotNull(PhotoRating.from(3)))

        val status = db.entryDao().observeEntryStatuses().first().single()
        assertEquals(4, status.bestRatingHalfStars)
        assertEquals(thumbnailRelativePath(second.captureId), status.thumbPath)
        registrar.setCover(owl, CoverChoice.Sighting(existing.captureId))
        assertEquals(original.thumbPath, db.entryDao().observeEntryStatuses().first().single().thumbPath)
        assertEquals(listOf(3, 4), db.captureDao().observeRatedPhotos().first().map { it.halfStars }.sorted())
        assertEquals(2, status.captureCount)
        assertEquals(original.takenAt, status.caughtAt)
    }

    @Test
    fun deletingTheFavoriteLeavesNoDanglingColumnAndTheGridFallsBack() = runBlocking {
        val first = (registrar.register("western-screech-owl", "content://photos/1")
            as CaptureRegistrar.RegisterResult.Registered).captureId
        clock = 2_000L
        val second = (registrar.register("western-screech-owl", "content://photos/2")
            as CaptureRegistrar.RegisterResult.Registered).captureId
        registrar.setCover("western-screech-owl", CoverChoice.Sighting(first))

        registrar.deleteCapture(first)

        assertNull(db.entryDao().entryOnce("western-screech-owl")!!.favoriteCaptureId)
        val status = db.entryDao().observeEntryStatuses().first().single()
        assertEquals(thumbnailRelativePath(second), status.thumbPath)
    }

    @Test
    fun deletingTheLastCaptureRevertsTheSpeciesButKeepsTheSpeciesRow() = runBlocking {
        val only = (registrar.register("western-screech-owl", "content://photos/1")
            as CaptureRegistrar.RegisterResult.Registered).captureId

        registrar.deleteCapture(only)

        assertNull(db.entryDao().entryOnce("western-screech-owl"))
        assertEquals(0, db.captureDao().countForSpecies("western-screech-owl"))
        assertNotNull(
            "the catalogue row itself is never touched",
            db.speciesDao().observeSpeciesById("western-screech-owl").first(),
        )
    }

    @Test
    fun theSameGalleryPhotoRegisteredTwiceIsCountedByUri() = runBlocking {
        registrar.register("western-screech-owl", "content://photos/shared")
        registrar.register("great-blue-heron", "content://photos/shared")

        assertEquals(2, db.captureDao().countForUri("content://photos/shared"))
        assertTrue("the shared grant must survive one deletion", photos.released.isEmpty())

        registrar.deleteCapture("cap-1")
        assertTrue(photos.released.isEmpty())

        registrar.deleteCapture("cap-2")
        assertEquals(listOf("content://photos/shared"), photos.released)
    }

    @Test
    fun unlinkingNullsTheReferenceAndTheStatusRowSkipsIt() = runBlocking {
        val first = (registrar.register("western-screech-owl", "content://photos/1")
            as CaptureRegistrar.RegisterResult.Registered).captureId
        val second = (registrar.register("western-screech-owl", "content://photos/2")
            as CaptureRegistrar.RegisterResult.Registered).captureId

        registrar.unlinkPhoto(first)

        val row = db.captureDao().captureOnce(first)!!
        assertNull(row.photoUri)
        assertNull(row.thumbPath)
        assertEquals(37.8, row.lat!!, 0.0001)
        assertNotNull("the catch survives", db.entryDao().entryOnce("western-screech-owl"))
        // D61: the favourite is photoless now, so the status row falls through to the earliest
        // capture that still has a thumbnail rather than to the earliest capture.
        val status = db.entryDao().observeEntryStatuses().first().single()
        assertEquals(thumbnailRelativePath(second), status.thumbPath)
        assertEquals(listOf("content://photos/1"), photos.released)
    }

    @Test
    fun reLinkingUpdatesTheReferenceInPlace() = runBlocking {
        val id = (registrar.register("western-screech-owl", "content://photos/old")
            as CaptureRegistrar.RegisterResult.Registered).captureId

        registrar.relink(id, "content://photos/new")

        val row = db.captureDao().captureOnce(id)!!
        assertEquals("content://photos/new", row.photoUri)
        assertEquals(1_000L, row.createdAt)
        assertNotNull(db.entryDao().entryOnce("western-screech-owl"))
    }

    /** Only the gallery is faked; the store under test is real Room. */
    private class FakeGateway : PhotoGateway {
        val released = mutableListOf<String>()
        override fun persistGrant(uri: String) = true
        override fun releaseGrant(uri: String) { released += uri }
        override fun persistedGrantCount() = released.size
        // Coordinates, because D60 refuses a registration with no place and nothing here is
        // about the place.
        override fun readExif(uri: String) = ExifFacts(lat = 37.8, lng = -122.3)
        override fun writeThumbnail(captureId: String, uri: String) =
            thumbnailRelativePath(captureId)
        override fun writeLocalCopy(captureId: String, uri: String) = null
        override fun deleteOwnedFile(relativePath: String) = Unit
        override fun resolve(photoUri: String?, localCopyPath: String?) =
            resolvePhotoRef(photoUri, localCopyPath) { null }
        override fun displayName(uri: String) = null
    }
}
