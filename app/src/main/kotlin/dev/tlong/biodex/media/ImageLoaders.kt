package dev.tlong.biodex.media

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import coil3.request.CachePolicy
import java.io.File
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath

/** ARCHITECTURE.md 5.3: `cacheDir/coil_images`, 250 MB. */
const val IMAGE_CACHE_DIR = "coil_images"
const val IMAGE_CACHE_BYTES = 250L * 1024 * 1024

/** Online identification previews can use memory. The disk cache is retained so
 * Settings can measure and clear downloads from previous versions (D117).
 */
fun buildImageLoader(
    context: Context,
    client: OkHttpClient,
    cacheDirectory: File = File(context.cacheDir, IMAGE_CACHE_DIR),
): ImageLoader = ImageLoader.Builder(context)
    .components { add(OkHttpNetworkFetcherFactory(callFactory = { client })) }
    .diskCache {
        DiskCache.Builder()
            .directory(cacheDirectory.toOkioPath())
            .maxSizeBytes(IMAGE_CACHE_BYTES)
            .build()
    }
    .diskCachePolicy(CachePolicy.DISABLED)
    .crossfade(true)
    .build()
