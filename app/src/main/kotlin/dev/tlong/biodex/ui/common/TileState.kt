package dev.tlong.biodex.ui.common

import dev.tlong.biodex.domain.SpeciesSummary

/** Cover choice never changes catch state or photo ratings. */
enum class TileState {
    /** Any kingdom, not yet caught: the reference picture dimmed on `silBg`, else the silhouette. */
    UNCAUGHT,

    /**
     * Caught, with no photograph of the user's own — every photo unlinked (D61), or gone from
     * the gallery. On an `accentSoft` ground with an `accent` hairline border and a leaf glyph.
     */
    CAUGHT_NO_OWN_PHOTO,

    /**
     * Caught, with the user's own photograph on the entry. The neutral card chrome it has
     * always had.
     */
    CAUGHT_OWN_PHOTO,
}

fun tileStateFor(species: SpeciesSummary): TileState = when {
    !species.caught -> TileState.UNCAUGHT
    species.thumbPath != null -> TileState.CAUGHT_OWN_PHOTO
    else -> TileState.CAUGHT_NO_OWN_PHOTO
}

sealed interface TileImage {
    data class Sketch(val asset: String) : TileImage
    data class OwnThumbnail(val path: String) : TileImage
}

/** Each curated ID has one color plate. Imported IDs never become arbitrary paths. */
private val assetId = Regex("[A-Za-z0-9_-]+")

fun tileImageSources(species: SpeciesSummary): List<TileImage> {
    val own = species.thumbPath?.takeIf { species.caught }?.let { TileImage.OwnThumbnail(it) }
    val sketch = species.sketchId?.takeIf(assetId::matches)?.let {
        TileImage.Sketch("file:///android_asset/sketches/$it.webp")
    }
    return if (species.preferOwnPhoto) listOfNotNull(own, sketch) else listOfNotNull(sketch, own)
}

fun tileDrawsDimmed(state: TileState): Boolean = state == TileState.UNCAUGHT

/** A sighting without a photo keeps its accent even when artwork is available. */
fun tileWearsAccentChrome(state: TileState): Boolean = state == TileState.CAUGHT_NO_OWN_PHOTO

/** A stronger check distinguishes a caught silhouette when all local images failed. */
fun tileWearsLoudTick(state: TileState, showingSilhouette: Boolean): Boolean =
    state != TileState.UNCAUGHT && showingSilhouette

/** The glyph in the label; null for the two states that carry no mark. */
fun tileGlyph(state: TileState): String? =
    if (state == TileState.CAUGHT_NO_OWN_PHOTO) LEAF_GLYPH else null

/**
 * Path-neutral on purpose (§5.3). A plant typed in by name gets the same mark as one named
 * through Pl@ntNet, because the capture row does not record how it was named — a persistent
 * "identified with Pl@ntNet" mark would need a column the design declined to add (Q06).
 */
const val NO_OWN_PHOTO_MARK = "caught — no photo of your own"

private const val LEAF_GLYPH = "🍃"
