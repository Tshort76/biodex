package dev.tlong.biodex.data.backup

import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.data.photo.PhotoRef
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.domain.SpeciesSource
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A real export through a real `ZipOutputStream`, read back through a real `ZipInputStream`
 * and imported into a second (empty) install — all of it in memory.
 *
 * This is the test that would catch the failure S01 exists to prevent: an archive that the
 * user believes holds their photos and does not.
 */
class BackupRoundTripTest {

    private val owl = BackupSpecies(
        id = "western-screech-owl",
        source = "curated",
        dexNumber = 21,
        commonName = "Western Screech-Owl",
        taxClass = "bird",
        silhouetteRes = "sil_bird",
    )

    private val thrush = BackupSpecies(
        id = "user-1",
        source = "user",
        dexNumber = 9001,
        commonName = "Varied Thrush",
        taxClass = "bird",
        silhouetteRes = "sil_bird",
        ecosystemIds = listOf("coastal-rainforest"),
    )

    /** One resolvable gallery photo, one local copy, one revoked reference. */
    private fun exportSide(): Pair<FakeBackupStore, FakeBackupGateway> {
        val live = capture("live", speciesId = "western-screech-owl").copy(
            metadata = SightingMetadata(framing = PhotoFraming(.3f, .6f, 3f)),
        )
        val copied = capture(
            "copied",
            speciesId = "user-1",
            localCopyPath = "photos/copied.jpg",
        )
        val broken = capture("broken", speciesId = "western-screech-owl")

        val gateway = FakeBackupGateway(
            ownedFiles = mutableMapOf(
                "thumbnails/live.jpg" to "thumb-live".toByteArray(),
                "thumbnails/copied.jpg" to "thumb-copied".toByteArray(),
                "thumbnails/broken.jpg" to "thumb-broken".toByteArray(),
                "photos/copied.jpg" to "full-copied".toByteArray(),
            ),
            gallery = mutableMapOf(live.photoUri!! to "full-live".toByteArray()),
            refs = mutableMapOf(
                "live" to PhotoRef.Available(live.photoUri!!),
                "copied" to PhotoRef.LocalCopy("photos/copied.jpg"),
                "broken" to PhotoRef.Revoked,
            ),
        )
        val store = FakeBackupStore(
            snapshot = BackupSnapshot(
                regionId = "pacific",
                species = listOf(owl, thrush),
                entries = listOf(
                    BackupEntry("western-screech-owl", 100L, "live", preferOwnPhoto = true),
                    BackupEntry("user-1", 200L, "copied"),
                ),
                captures = listOf(live, copied, broken),
            ),
        )
        return store to gateway
    }

    @Test
    fun `export writes every resolvable photo and reports the one it could not`() = runBlocking {
        val (store, gateway) = exportSide()
        val result = BackupService(store, gateway) { 1_700_000_000_000L }.export()

        val success = result as BackupService.ExportResult.Success
        val names = entryNames(gateway.archives.values.single())

        assertTrue("photos/live.jpg" in names)
        assertTrue("photos/copied.jpg" in names)
        assertFalse("the revoked photo cannot be in the archive", "photos/broken.jpg" in names)
        assertEquals(setOf("thumbnails/live.jpg", "thumbnails/copied.jpg", "thumbnails/broken.jpg"),
            names.filter { it.startsWith("thumbnails/") }.toSet())

        assertEquals(2, success.report.fullSizeIncluded)
        assertEquals(1, success.report.missingRevoked)
        assertEquals(3, success.report.thumbnailsIncluded)
        assertFalse(success.report.complete)
        assertTrue(success.shareUri.startsWith("archive://biodex-backup-"))
        assertTrue(success.fileName.endsWith(".zip"))
    }

    @Test
    fun `a photo that fails mid-copy is reported, not silently claimed`() = runBlocking {
        val (store, gateway) = exportSide()
        // The reference resolved a moment ago and the bytes are gone now.
        gateway.gallery[store.snapshot.captures.first().photoUri!!] = null

        val result = BackupService(store, gateway).export() as BackupService.ExportResult.Success
        val names = entryNames(gateway.archives.values.single())
        val manifest = manifestOf(gateway.archives.values.single())

        assertFalse("photos/live.jpg" in names)
        assertNull(manifest.captures.first { it.id == "live" }.photoEntry)
        assertEquals(
            PhotoDisposition.MISSING_UNREADABLE.name,
            manifest.captures.first { it.id == "live" }.photoStatus,
        )
        assertEquals(1, result.report.missingUnreadable)
    }

    @Test
    fun `the manifest names only entries the archive actually contains`() = runBlocking {
        val (store, gateway) = exportSide()
        BackupService(store, gateway).export()
        val bytes = gateway.archives.values.single()
        val names = entryNames(bytes)

        manifestOf(bytes).captures.forEach { archived ->
            archived.thumbEntry?.let { assertTrue("$it is claimed but absent", it in names) }
            archived.photoEntry?.let { assertTrue("$it is claimed but absent", it in names) }
        }
    }

    @Test
    fun `an archive imports onto a fresh install with its photos`() = runBlocking {
        val (store, gateway) = exportSide()
        val exported = BackupService(store, gateway).export()
        val shareUri = (exported as BackupService.ExportResult.Success).shareUri

        // A different phone: the same catalogue, nothing caught, no user species.
        val fresh = FakeBackupStore(
            local = LocalSnapshot(
                speciesSources = mapOf("western-screech-owl" to SpeciesSource.CURATED),
                ecosystemIds = setOf("coastal-rainforest"),
            ),
        )
        val target = FakeBackupGateway()
        target.archives += gateway.archives

        val imported = BackupService(fresh, target).import(shareUri)
        val report = (imported as BackupService.ImportResult.Success).report
        val plan = fresh.applied!!

        assertEquals(3, report.capturesAdded)
        assertEquals(2, report.photosRestored)
        assertEquals(3, report.thumbnailsRestored)
        assertEquals(1, report.speciesAdded)
        assertEquals(2, report.entriesAdded)

        // M46: the picture preference rides along with the entry it belongs to.
        assertTrue(plan.entriesToWrite.first { it.speciesId == "western-screech-owl" }.preferOwnPhoto)
        assertFalse(plan.entriesToWrite.first { it.speciesId == "user-1" }.preferOwnPhoto)

        assertEquals(PhotoFraming(.3f, .6f, 3f),
            plan.capturesToInsert.first { it.capture.id == "live" }.capture.metadata.framing)
        assertNull(plan.capturesToInsert.first { it.capture.id == "copied" }.capture.metadata.framing)

        // The bytes really landed in the new install's own storage.
        assertEquals("full-live", String(target.ownedFiles.getValue("photos/live.jpg")))
        assertEquals("full-copied", String(target.ownedFiles.getValue("photos/copied.jpg")))
        assertEquals("thumb-broken", String(target.ownedFiles.getValue("thumbnails/broken.jpg")))

        // The capture whose photo was already gone restores as thumbnail-only, with no
        // false claim of a local copy.
        assertNull(plan.capturesToInsert.first { it.capture.id == "broken" }.capture.localCopyPath)
    }

    @Test
    fun `a tagged sighting keeps its sex across backup and restore`() = runBlocking {
        SightingSex.entries.forEach { sex -> assertSexRoundTrip(sex) }
    }

    private suspend fun assertSexRoundTrip(sex: SightingSex) {
        val mallard = owl.copy(id = "mallard", commonName = "Mallard")
        val sighting = capture("mallard-sighting", speciesId = mallard.id).copy(
            photo = null,
            metadata = SightingMetadata(sex = sex),
        )
        val store = FakeBackupStore(
            snapshot = BackupSnapshot("pacific", listOf(mallard), emptyList(), listOf(sighting)),
        )
        val gateway = FakeBackupGateway()
        val backup = BackupService(store, gateway).export() as BackupService.ExportResult.Success
        val fresh = FakeBackupStore(
            local = LocalSnapshot(speciesSources = mapOf(mallard.id to SpeciesSource.CURATED)),
        )

        BackupService(fresh, gateway).import(backup.shareUri)

        assertEquals(sex, fresh.applied!!.capturesToInsert.single().capture.sex)
    }

    @Test
    fun `optional insect stages survive backup and restore`() = runBlocking {
        val insect = owl.copy(id = "monarch", commonName = "Monarch", taxClass = "insect")
        val tagged = capture("caterpillar", speciesId = insect.id).copy(
            photo = null,
            metadata = SightingMetadata(insectStage = InsectStage.LARVA),
        )
        val adult = tagged.copy(id = "adult", metadata = SightingMetadata(insectStage = InsectStage.ADULT))
        val untagged = tagged.copy(id = "other-sighting", metadata = SightingMetadata())
        val store = FakeBackupStore(
            snapshot = BackupSnapshot("pacific", listOf(insect), emptyList(), listOf(tagged, adult, untagged)),
        )
        val gateway = FakeBackupGateway()
        val backup = BackupService(store, gateway).export() as BackupService.ExportResult.Success
        val fresh = FakeBackupStore(
            local = LocalSnapshot(speciesSources = mapOf(insect.id to SpeciesSource.CURATED)),
        )

        BackupService(fresh, gateway).import(backup.shareUri)

        val restored = fresh.applied!!.capturesToInsert.associate { it.capture.id to it.capture.insectStage }
        assertEquals(
            mapOf(tagged.id to InsectStage.LARVA, adult.id to InsectStage.ADULT, untagged.id to null),
            restored,
        )
    }

    @Test
    fun `ratings keep their half stars and older sightings stay unrated after restore`() = runBlocking {
        val rated = capture("rated", speciesId = owl.id).copy(
            photo = null,
            metadata = SightingMetadata(rating = PhotoRating.from(5), shiny = true),
        )
        val unrated = rated.copy(id = "unrated", metadata = SightingMetadata())
        val store = FakeBackupStore(
            snapshot = BackupSnapshot("pacific", listOf(owl), emptyList(), listOf(rated, unrated)),
        )
        val gateway = FakeBackupGateway()
        val backup = BackupService(store, gateway).export() as BackupService.ExportResult.Success
        val fresh = FakeBackupStore(
            local = LocalSnapshot(speciesSources = mapOf(owl.id to SpeciesSource.CURATED)),
        )

        BackupService(fresh, gateway).import(backup.shareUri)

        val restored = fresh.applied!!.capturesToInsert
            .associate { it.capture.id to it.capture.ratingHalfStars }
        assertEquals(mapOf(rated.id to 5, unrated.id to null), restored)
        assertEquals(
            mapOf(rated.id to true, unrated.id to false),
            fresh.applied!!.capturesToInsert.associate { it.capture.id to it.capture.metadata.shiny },
        )
    }

    @Test
    fun `importing the same archive twice adds nothing the second time`() = runBlocking {
        val (store, gateway) = exportSide()
        val shareUri =
            (BackupService(store, gateway).export() as BackupService.ExportResult.Success).shareUri

        val fresh = FakeBackupStore(
            local = LocalSnapshot(
                speciesSources = mapOf("western-screech-owl" to SpeciesSource.CURATED),
            ),
        )
        val target = FakeBackupGateway()
        target.archives += gateway.archives
        val service = BackupService(fresh, target)

        service.import(shareUri)
        // Pretend the first import landed: the same ids are now local.
        fresh.local = fresh.local.copy(
            captureIds = setOf("live", "copied", "broken"),
            speciesSources = fresh.local.speciesSources + ("user-1" to SpeciesSource.USER),
            entries = mapOf(
                "western-screech-owl" to LocalEntry(100L, "live"),
                "user-1" to LocalEntry(200L, "copied"),
            ),
        )
        val second = service.import(shareUri) as BackupService.ImportResult.Success

        assertEquals(0, second.report.capturesAdded)
        assertEquals(0, second.report.speciesAdded)
        assertEquals(3, second.report.capturesAlreadyPresent)
        assertTrue(fresh.applied!!.entriesToWrite.isEmpty())
    }

    @Test
    fun `a file that is not an archive is refused rather than half-applied`() = runBlocking {
        val gateway = FakeBackupGateway()
        gateway.archives["junk"] = "not a zip at all".toByteArray()
        val store = FakeBackupStore()

        val result = BackupService(store, gateway).import("archive://junk")

        assertTrue(result is BackupService.ImportResult.Failed)
        assertNull(store.applied)
    }

    @Test
    fun `an empty collection is not exported as an empty archive`() = runBlocking {
        val result = BackupService(FakeBackupStore(), FakeBackupGateway()).export()
        assertEquals(BackupService.ExportResult.NothingToExport, result)
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun entryNames(zipBytes: ByteArray): Set<String> {
        val names = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                names += entry.name
                entry = zip.nextEntry
            }
        }
        return names
    }

    private fun manifestOf(zipBytes: ByteArray): BackupManifest {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == MANIFEST_ENTRY) {
                    val text = zip.readBytes().toString(Charsets.UTF_8)
                    return json.decodeFromString(BackupManifest.serializer(), text)
                }
                entry = zip.nextEntry
            }
        }
        error("no manifest in the archive")
    }

    // -----------------------------------------------------------------------
    // The BioDex manifest fields (11.1). An archive outlives the app that wrote it, so
    // both directions matter: a fungus must survive the round trip with its kingdom, and
    // a v3 archive written before the second kingdom existed must still open.
    // -----------------------------------------------------------------------

    @Test
    fun `a fungus round-trips with its kingdom, uses and note`() = runBlocking {
        val agaric = BackupSpecies(
            id = "user-2",
            source = "user",
            dexNumber = 9002,
            commonName = "Fly Agaric",
            taxClass = "mushroom",
            silhouetteRes = "sil_mushroom",
            kingdom = "fungus",
            uses = listOf("edible"),
            usesNote = "Under birches. Caution: hallucinogenic and toxic raw.",
        )
        // An export with nothing caught writes no archive at all, so the species needs a
        // capture behind it — which is also the only way a user-added species exists.
        val photo = capture("agaric-shot", speciesId = "user-2")
        val gateway = FakeBackupGateway(
            ownedFiles = mutableMapOf("thumbnails/agaric-shot.jpg" to "thumb".toByteArray()),
            gallery = mutableMapOf(photo.photoUri!! to "full".toByteArray()),
            refs = mutableMapOf("agaric-shot" to PhotoRef.Available(photo.photoUri!!)),
        )
        val store = FakeBackupStore(
            snapshot = BackupSnapshot(
                regionId = "pacific",
                species = listOf(owl, agaric),
                entries = listOf(BackupEntry("user-2", 100L, "agaric-shot")),
                captures = listOf(photo),
            ),
        )

        BackupService(store, gateway).export()
        val restored = manifestOf(gateway.archives.values.single())
            .species.single { it.id == "user-2" }

        assertEquals("BioDex", manifestOf(gateway.archives.values.single()).app)
        assertEquals("fungus", restored.kingdom)
        assertEquals(listOf("edible"), restored.uses)
        assertEquals("Under birches. Caution: hallucinogenic and toxic raw.", restored.usesNote)
    }

    @Test
    fun `a v3 archive with none of the new fields still parses, as the animal it was`() {
        val v3 = """
            {"formatVersion":1,"app":"AnimalDex","exportedAt":1,"regionId":"pacific",
             "species":[{"id":"user-1","source":"user","dexNumber":1001,
                         "commonName":"Varied Thrush","taxClass":"bird",
                         "silhouetteRes":"sil_bird"}],
             "entries":[{"speciesId":"western-screech-owl","caughtAt":10}],"captures":[]}
        """.trimIndent()

        val manifest = Json { ignoreUnknownKeys = true }.decodeFromString<BackupManifest>(v3)
        val species = manifest.species.single()

        // An entry written before the picture preference existed reads as "reference".
        assertFalse(manifest.entries.single().preferOwnPhoto)

        assertEquals("animal", species.kingdom)
        assertTrue(species.uses.isEmpty())
        assertNull(species.usesNote)

        // And its 1001 is re-based onto the user block.
        val plan = planImport(manifest, LocalSnapshot())
        assertEquals(9001, plan.speciesToInsert.single().dexNumber)
    }
}
