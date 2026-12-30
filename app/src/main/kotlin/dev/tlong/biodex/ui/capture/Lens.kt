package dev.tlong.biodex.ui.capture

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * D72/D78/D127. Opens [photoUri] in Google Lens. A deliberate tap can fall back to the share
 * sheet; the automatic handoff stays in Identify when Lens is unavailable. When present, the
 * [prompt] goes on the clipboard for pasting into Lens's question box (D85, D92).
 */
fun openInLens(context: Context, photoUri: String, prompt: String?, allowChooser: Boolean): Boolean {
    val opened = startLensActivity(context, lensIntentFor(photoUri)) ||
        (allowChooser && startLensActivity(context, lensChooserFor(photoUri)))
    if (!opened) return false
    prompt?.let {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("Question for Lens", it))
    }
    return true
}

private fun startLensActivity(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

/**
 * S06's Google Lens hand-off. There is no Lens-specific API worth using here: an ordinary
 * image share is what the user's actual workflow already does, and Lens is one of the targets
 * the chooser offers. `FLAG_GRANT_READ_URI_PERMISSION` is what lets the receiving app open a
 * URI this app only has a read grant on.
 */
private fun lensChooserFor(photoUri: String): Intent =
    Intent.createChooser(imageShare(photoUri), "Identify this photo")

/**
 * D72. The same share, addressed to Lens's own share target in the Google app, so the 🔍 opens
 * Lens rather than a sheet of contacts. Started directly rather than resolved first — resolving
 * another package needs a `<queries>` entry — so a phone without the Google app throws
 * `ActivityNotFoundException` and the caller falls back to [lensChooserFor].
 */
private fun lensIntentFor(photoUri: String): Intent =
    imageShare(photoUri).setClassName(
        "com.google.android.googlequicksearchbox",
        "com.google.android.apps.search.lens.LensShareEntryPointActivity",
    )

private fun imageShare(photoUri: String): Intent = Intent(Intent.ACTION_SEND).apply {
    type = "image/*"
    putExtra(Intent.EXTRA_STREAM, Uri.parse(photoUri))
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
