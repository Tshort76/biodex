package dev.tlong.biodex

import dev.tlong.biodex.data.usage.Usage
import android.content.Context
import coil3.ImageLoader
import dev.tlong.biodex.data.backup.AndroidBackupGateway
import dev.tlong.biodex.data.backup.BackupGateway
import dev.tlong.biodex.data.backup.BackupService
import dev.tlong.biodex.data.backup.RoomBackupStore
import dev.tlong.biodex.data.catalogue.AndroidAssetReader
import dev.tlong.biodex.data.catalogue.CATALOGUE_ASSET_PATHS
import dev.tlong.biodex.data.catalogue.CatalogueImporter
import dev.tlong.biodex.data.catalogue.RoomCatalogueStore
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.net.GbifClient
import dev.tlong.biodex.data.net.JsonFetcher
import dev.tlong.biodex.data.net.OkHttpJsonFetcher
import dev.tlong.biodex.data.net.SpeciesLookupRepository
import dev.tlong.biodex.data.net.WikipediaClient
import dev.tlong.biodex.data.photo.AndroidPhotoGateway
import dev.tlong.biodex.data.photo.AndroidPlaceNamer
import dev.tlong.biodex.data.photo.CaptureRegistrar
import dev.tlong.biodex.data.photo.PhotoGateway
import dev.tlong.biodex.data.photo.PlaceNamer
import dev.tlong.biodex.data.photo.RoomCaptureStore
import dev.tlong.biodex.data.place.AssetPlaceGazetteer
import dev.tlong.biodex.data.place.PlaceGazetteer
import dev.tlong.biodex.data.repo.AddSpeciesRegistrar
import dev.tlong.biodex.data.repo.DexRepository
import dev.tlong.biodex.data.repo.RoomUserSpeciesStore
import dev.tlong.biodex.data.repo.UserNameSweep
import dev.tlong.biodex.data.settings.AppSettings
import dev.tlong.biodex.media.AndroidNetworkMonitor
import dev.tlong.biodex.media.CacheManager
import dev.tlong.biodex.media.NetworkMonitor
import dev.tlong.biodex.media.buildImageLoader
import dev.tlong.biodex.ui.addspecies.AddSpeciesDraftHolder
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Cache
import okhttp3.OkHttpClient

/** Process-scoped services and their dependencies. */
class AppContainer(val appContext: Context) {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val ratingPreferences by lazy {
        dev.tlong.biodex.data.settings.RatingPreferences(appContext.noBackupFilesDir, applicationScope)
    }
    val usage by lazy { Usage(appContext.noBackupFilesDir, applicationScope) }

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }

    val dexRepository: DexRepository by lazy {
        DexRepository(database, applicationScope, settings.activeRegion, settings.sexTrackingOverrides) {
            appContext.assets.list("sketches").orEmpty().filter { it.endsWith(".webp") }
                .map { it.removeSuffix(".webp") }.toSet()
        }
    }
    val captureStore by lazy { RoomCaptureStore(database) }
    val userSpeciesStore by lazy { RoomUserSpeciesStore(database) }

    /** The platform half of the photo layer (ARCHITECTURE.md 4). */
    val photoGateway: PhotoGateway by lazy { AndroidPhotoGateway(appContext) }

    /**
     * D68. The region's bundled place names, behind the "Where was this?" prompt. A singleton
     * because the parse is the expensive part and the result is 45,000 rows of immutable text;
     * the asset itself is not read until something asks for a suggestion.
     */
    val placeGazetteer: PlaceGazetteer by lazy { AssetPlaceGazetteer(appContext) }

    /** S03 and the app's other preferences (4.5: plain SharedPreferences). */
    val settings: AppSettings by lazy { AppSettings(appContext) }

    /**
     * The core loop's write path. `keepLocalCopy` is S03's setting, read **on every
     * registration** rather than captured: flipping the switch has to affect the next photo,
     * not the next process.
     */
    val captureRegistrar: CaptureRegistrar by lazy {
        CaptureRegistrar(
            store = captureStore,
            photos = photoGateway,
            keepLocalCopy = settings::keepLocalCopyNow,
            places = placeNamer,
        )
    }

    /** D56: names a photo's GPS, for a sighting's label and for the question copied for Lens (D92). */
    val placeNamer: PlaceNamer by lazy { AndroidPlaceNamer(appContext) }

    /**
     * ARCHITECTURE.md 5.2's single client. The User-Agent interceptor is not politeness:
     * Wikimedia rejects generic clients, so without it every reference image 403s.
     */
    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cache(Cache(File(appContext.cacheDir, "http"), HTTP_CACHE_BYTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build(),
                )
            }
            .build()
    }

    /**
     * Media bytes bypass the 20 MB HTTP cache: images have Coil's own 250 MB disk cache, so
     * letting them also write here would evict lookup responses for nothing.
     */
    private val mediaHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder().cache(null).build()
    }

    /** Installed as Coil's app-wide singleton by [App]; see 5.3. */
    val imageLoader: ImageLoader by lazy { buildImageLoader(appContext, mediaHttpClient) }

    val networkMonitor: NetworkMonitor by lazy { AndroidNetworkMonitor(appContext) }

    /** Settings' cache management (5.3). */
    val cacheManager: CacheManager by lazy {
        CacheManager(context = appContext, imageLoader = { imageLoader })
    }

    // -----------------------------------------------------------------------
    // User species (M18–M21).
    // -----------------------------------------------------------------------

    /** The one platform seam of the network layer; everything above it is testable Kotlin. */
    private val jsonFetcher: JsonFetcher by lazy { OkHttpJsonFetcher(httpClient) }

    val speciesLookupRepository: SpeciesLookupRepository by lazy {
        SpeciesLookupRepository(
            gbif = GbifClient(jsonFetcher),
            wikipedia = WikipediaClient(jsonFetcher),
        )
    }

    /** 6.1's Register→Confirm hand-off. In memory: a draft's whole life is two screens. */
    val addSpeciesDrafts: AddSpeciesDraftHolder by lazy { AddSpeciesDraftHolder() }

    val addSpeciesRegistrar: AddSpeciesRegistrar by lazy {
        AddSpeciesRegistrar(store = userSpeciesStore, regionId = { settings.activeRegion.value })
    }

    // -----------------------------------------------------------------------
    // Export and import (S01).
    // -----------------------------------------------------------------------

    private val backupGateway: BackupGateway by lazy {
        AndroidBackupGateway(appContext, photoGateway)
    }

    val backupService: BackupService by lazy {
        BackupService(store = RoomBackupStore(database), gateway = backupGateway)
    }

    /** D94: one importer per bundled region, each with its own catalogue version. */
    private val catalogueImporters: List<CatalogueImporter> by lazy {
        val assets = AndroidAssetReader(appContext)
        val store = RoomCatalogueStore(database)
        CATALOGUE_ASSET_PATHS.mapIndexed { index, path ->
            CatalogueImporter(assets = assets, store = store, assetPath = path, regionSortOrder = index)
        }
    }

    /**
     * ARCHITECTURE.md 3.3: runs on `Application` start on a background dispatcher. The grid
     * shows its normal loading state meanwhile; an empty or failed import leaves the
     * database untouched rather than crashing.
     */
    fun startCatalogueImport() {
        applicationScope.launch {
            catalogueImporters.forEach { it.import() }
            // D45: after the catalogue is settled, spell the user's own rows the way M45 spells
            // a new one. Idempotent, and a handful of rows, so it needs no flag to remember.
            UserNameSweep(database).run()
        }
    }
}

/** 5.2: enough to identify the app to Wikimedia and GBIF. */
private const val USER_AGENT = "BioDex/1.0 (personal Android app; https://github.com/Tshort76/biodex)"

/** 5.2: the API-lookup response cache. Media never writes here — see `mediaHttpClient`. */
private const val HTTP_CACHE_BYTES = 20L * 1024 * 1024

/** Reaches the container from a composable: `LocalContext.current.appContainer`. */
val Context.appContainer: AppContainer
    get() = (applicationContext as App).container
