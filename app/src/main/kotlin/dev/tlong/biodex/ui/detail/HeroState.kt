package dev.tlong.biodex.ui.detail

import java.net.URI

/** Only HTTPS photos are eligible for preview. Otherwise search by name. */
internal fun referencePhotosUrl(url: String?, scientificName: String?, commonName: String): String {
    if (url != null) {
        val uri = runCatching { URI(url) }.getOrNull()
        if (uri?.scheme == "https" && uri.host != null) return url
    }
    val name = scientificName?.takeIf { it.isNotBlank() } ?: commonName
    return googleSearchUrl(name) + "&tbm=isch"
}
