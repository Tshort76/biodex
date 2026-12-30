package dev.tlong.biodex.ui.settings

import android.content.Intent
import android.net.Uri

/**
 * S01's share sheet. The archive lives in `cacheDir/exports` and is handed out through the
 * app's FileProvider, so the receiving app gets a `content://` URI with a read grant rather
 * than a `file://` path Android would refuse to pass.
 */
internal fun archiveChooserFor(uri: String, fileName: String): Intent {
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "application/zip"
        putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
        putExtra(Intent.EXTRA_TITLE, fileName)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(share, "Save your BioDex backup")
}

/**
 * A ZIP is often typed `application/octet-stream` by whichever app wrote it, and Google
 * Drive types its own downloads differently again, so the picker accepts both rather than
 * greying out the file the user came here for.
 */
internal val ARCHIVE_MIME_TYPES = arrayOf("application/zip", "application/octet-stream")
