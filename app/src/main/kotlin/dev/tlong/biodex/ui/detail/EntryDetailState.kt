package dev.tlong.biodex.ui.detail

import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.DexProgress
import dev.tlong.biodex.domain.Ecosystem
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.domain.UsesNote
import dev.tlong.biodex.ui.common.UsesContent
import dev.tlong.biodex.domain.RangeGrid
import java.net.URLEncoder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Frame 2's state (M03/M04). Like the grid, the composition is a pure function over cold
 * flows so the JVM suite can check it without a device (ARCHITECTURE.md 6.2).
 */
data class EntryDetailUiState(
    val detail: SpeciesDetail? = null,
    /** The species' ecosystems as display names, in the catalogue's sort order. */
    val ecosystemNames: List<String> = emptyList(),
    /** The user's own photos, newest first (M04). Rendered from thumbnails only (M11). */
    val captures: List<Capture> = emptyList(),
    /** The counter the unlock reveal shows; also what the header would read after a catch. */
    val caughtCount: Int = 0,
    val totalCount: Int = 0,
    /** 5.3's network probe. Distinguishes "not cached yet" from "failed" in the image slot. */
    val online: Boolean = true,
    /** D34's shared map outline. Empty until the catalogue has been imported. */
    val rangeGrid: RangeGrid = RangeGrid.Empty,
    val loading: Boolean = true,
) {
    val missing: Boolean get() = !loading && detail == null

    /**
     * D34's mini-map, or null when there is nothing honest to draw — no outline yet, or a
     * species GBIF holds no records for, which includes every user-added species until a
     * backfill. An empty map frame would say "this species lives nowhere", which is a claim
     * the app has no business making; drawing nothing says nothing.
     */
    val rangeMap: RangeMapContent?
        get() {
            val cells = detail?.rangeCells.orEmpty()
            if (cells.isEmpty() || !rangeGrid.isUsable) return null
            return RangeMapContent(grid = rangeGrid, cells = cells.toSet())
        }

    /** A caution must remain visible even when the species has no use tags. */
    val uses: UsesContent?
        get() {
            val species = detail ?: return null
            val (_, caution) = UsesNote.cautionSplit(species.usesNote)
            if (species.summary.uses.isEmpty() && caution == null) return null
            return UsesContent(uses = species.summary.uses, usesNote = species.usesNote)
        }
}

/** What the mini-map needs: the shared outline, and this species' cells within it (D34). */
data class RangeMapContent(
    val grid: RangeGrid,
    val cells: Set<Int>,
)

fun entryDetailUiState(
    detail: Flow<SpeciesDetail?>,
    ecosystems: Flow<List<Ecosystem>>,
    captures: Flow<List<Capture>>,
    progress: Flow<DexProgress>,
    online: Flow<Boolean>,
    rangeGrid: Flow<RangeGrid> = kotlinx.coroutines.flow.flowOf(RangeGrid.Empty),
): Flow<EntryDetailUiState> {
    val fromRepository = combine(detail, ecosystems, captures, progress) { species, ecos, caps, prog ->
        EntryDetailUiState(
            detail = species,
            ecosystemNames = ecosystemNamesFor(species, ecos),
            captures = caps,
            // The reveal counts the species' collection.
            caughtCount = species?.let { prog.meterFor(it.summary.kingdom).caught }
                ?: prog.caughtCount,
            totalCount = species?.let { prog.meterFor(it.summary.kingdom).total }
                ?: prog.totalSpecies,
            loading = false,
        )
    }
    return combine(fromRepository, online, rangeGrid) { base, net, grid ->
        base.copy(online = net, rangeGrid = grid)
    }
}

/** Unknown ids are dropped rather than rendered raw; sort order is the catalogue's. */
internal fun ecosystemNamesFor(
    detail: SpeciesDetail?,
    ecosystems: List<Ecosystem>,
): List<String> {
    if (detail == null) return emptyList()
    val ids = detail.summary.ecosystemIds.toSet()
    return ecosystems.filter { it.id in ids }.sortedBy { it.sortOrder }.map { it.name }
}

/**
 * D104. Where the entry's link goes: the species' own page when it has one, and otherwise a
 * Google search on its names, so an obscure species with no Wikipedia article still has a way
 * out and no species carries a link the owner typed.
 */
internal fun entryLinkUrl(detail: SpeciesDetail): String =
    detail.infoUrl ?: googleSearchUrl(
        listOfNotNull(detail.summary.commonName, detail.summary.scientificName).distinct().joinToString(" "),
    )

internal fun googleSearchUrl(query: String): String =
    "https://www.google.com/search?q=" + URLEncoder.encode(query, Charsets.UTF_8.name())

/**
 * D99. What the detail screen's way out is called: "Wikipedia" for the page every catalogue
 * species and every lookup links to, and the bare host for anything else, so a link never
 * claims to be somewhere it is not.
 */
internal fun infoLinkLabel(url: String): String {
    val host = url.substringAfter("://").substringBefore('/').removePrefix("www.")
    return when {
        host == "wikipedia.org" || host.endsWith(".wikipedia.org") -> "Wikipedia"
        host == "google.com" -> "Google"
        host.isNotEmpty() -> host
        else -> "More"
    }
}
