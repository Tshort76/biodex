package dev.tlong.biodex.domain

/**
 * The plain models the UI consumes (ARCHITECTURE.md section 2). Nothing here knows
 * about Room, kotlinx-serialization or Android — mapping lives in `data/db/Mappers.kt`
 * and `data/catalogue/`.
 */

/**
 * The collection groups BioDex counts separately (DESIGN.md D12, D27). Never null on a species
 * row: a details-pending user-added species is an animal until a backfill says otherwise.
 *
 * `plant` was a member from v4 to v20 and is gone (D59): the importer never writes it, the
 * 5→6 migration deletes every row that carried it, and the backup import skips one. An
 * unknown wire name still falls back to `ANIMAL` below, which is why all three of those
 * doors have to hold.
 */
enum class Kingdom(val wireName: String) {
    ANIMAL("animal"),
    FUNGUS("fungus"),
    CACTI("cacti"), // Separate from legacy plant archives (D59).
    ;

    companion object {
        private val byWireName = entries.associateBy { it.wireName }

        /** Unknown or missing values fall back to `animal`, the shipped v1 behaviour. */
        fun fromWireName(value: String?): Kingdom =
            byWireName[value?.trim()?.lowercase()] ?: ANIMAL
    }
}

/**
 * DESIGN.md §2: bird / mammal / reptile / amphibian / fish / insect / other invertebrate,
 * plus the three fungal growth forms of D27.
 *
 * Every member carries its [kingdom], and `kingdom == taxClass.kingdom` is an invariant the
 * importer, the registrar and the backup import all enforce. `TaxClass.entries.filter` on it
 * is how a chip row or a picker gets its list — nothing iterates `entries` raw any more, or a
 * user-added sparrow would be offered "mushroom".
 */
enum class TaxClass(val wireName: String, val kingdom: Kingdom) {
    CACTUS("cactus", Kingdom.CACTI),
    BIRD("bird", Kingdom.ANIMAL),
    MAMMAL("mammal", Kingdom.ANIMAL),
    REPTILE("reptile", Kingdom.ANIMAL),
    AMPHIBIAN("amphibian", Kingdom.ANIMAL),
    FISH("fish", Kingdom.ANIMAL),
    INSECT("insect", Kingdom.ANIMAL),
    OTHER_INVERTEBRATE("other_invertebrate", Kingdom.ANIMAL),
    // Growth form, not taxonomy — an editorial choice (D13, D27). A forager recognises a
    // shelf fungus on a trunk before they can name its order.
    MUSHROOM("mushroom", Kingdom.FUNGUS),
    BRACKET("bracket", Kingdom.FUNGUS),
    OTHER_FUNGUS("other_fungus", Kingdom.FUNGUS),
    ;

    companion object {
        private val byWireName = entries.associateBy { it.wireName }

        /** Unknown or missing values fall back to `other_invertebrate` rather than throwing. */
        fun fromWireName(value: String?): TaxClass =
            byWireName[value?.trim()?.lowercase()] ?: OTHER_INVERTEBRATE

        /** The class a species falls back to when only its kingdom is known. */
        fun defaultFor(kingdom: Kingdom): TaxClass = when (kingdom) {
            Kingdom.ANIMAL -> OTHER_INVERTEBRATE
            Kingdom.FUNGUS -> OTHER_FUNGUS
            Kingdom.CACTI -> CACTUS
        }

        fun of(kingdom: Kingdom): List<TaxClass> = entries.filter { it.kingdom == kingdom }
    }
}

/**
 * A documented use of a species (D14, D48): the curated *Food source* tag, stored as
 * `edible` so the filter stays a plain membership test. It was `SpeciesUse` with a second,
 * Duke's-derived `MEDICINAL` member until the plants left (D59); a stored `medicinal` now
 * reads as no use at all.
 */
enum class SpeciesUse(val wireName: String) {
    EDIBLE("edible"),
    ;

    companion object {
        private val byWireName = entries.associateBy { it.wireName }

        /** Null for an unrecognised value: an unknown use is dropped, never guessed at. */
        fun fromWireName(value: String?): SpeciesUse? = byWireName[value?.trim()?.lowercase()]

        fun setFromWireNames(values: Collection<String>): Set<SpeciesUse> =
            values.mapNotNull { fromWireName(it) }.toSet()
    }
}

enum class SpeciesSource(val wireName: String) {
    CURATED("curated"),
    USER("user"),
    ;

    companion object {
        private val byWireName = entries.associateBy { it.wireName }

        fun fromWireName(value: String?): SpeciesSource =
            byWireName[value?.trim()?.lowercase()] ?: CURATED
    }
}

/**
 * One sortable integer column orders the whole grid (ARCHITECTURE.md 3.1, 11.1): curated
 * animals 1–224, curated fungi 4001–4030, user-added 9001 upward. Presentation subtracts
 * the base and renders `#021`, `F007` or `U01`.
 *
 * The bases are wide apart on purpose. A catalogue that grows — it went from 120 animals
 * to 224 (D50) — must not walk into the next range, or its last species would sort and
 * display as the next kingdom's. The 2001–2080 block held the plants until D59 and stays
 * empty.
 */
const val USER_DEX_NUMBER_BASE = 9000

/** Fungi sit above the animals and below the user block, leaving each room to grow. */
const val FUNGUS_DEX_NUMBER_BASE = 4000
const val CACTUS_DEX_NUMBER_BASE = 6000

/**
 * The stored number for a curated species the catalogue asset numbers per kingdom (1..n).
 * The asset stays readable — the curator writes 47, not 2047 — and the importer is the only
 * caller.
 */
fun storedDexNumber(kingdom: Kingdom, dexNumber: Int): Int = when (kingdom) {
    Kingdom.CACTI -> CACTUS_DEX_NUMBER_BASE + dexNumber
    Kingdom.ANIMAL -> dexNumber
    Kingdom.FUNGUS -> FUNGUS_DEX_NUMBER_BASE + dexNumber
}

/**
 * `#021` animal, `F007` fungus, `U01` user-added (M02). A U-number stays a U-number on a
 * catalogue species too: it is the number a merged user species kept in its own dex (D96).
 */
fun displayDexNumber(dexNumber: Int, source: SpeciesSource, kingdom: Kingdom): String =
    when (if (dexNumber > USER_DEX_NUMBER_BASE) SpeciesSource.USER else source) {
        SpeciesSource.USER ->
            "U" + (dexNumber - USER_DEX_NUMBER_BASE).toString().padStart(2, '0')

        SpeciesSource.CURATED -> when (kingdom) {
            Kingdom.CACTI -> "C" + (dexNumber - CACTUS_DEX_NUMBER_BASE).toString().padStart(3, '0')
            Kingdom.ANIMAL -> "#" + dexNumber.toString().padStart(3, '0')
            Kingdom.FUNGUS ->
                "F" + (dexNumber - FUNGUS_DEX_NUMBER_BASE).toString().padStart(3, '0')
        }
    }

/**
 * The `Caution:` rule (S09), written once so the detail screen and the confirm card
 * emphasise the same words. A note's caution sentence is rendered above the rest of it in
 * the stop colour, which only works if both screens split the string identically.
 */
object UsesNote {

    /**
     * Splits [note] into (the rest of the note, the caution sentence) at the first sentence
     * that begins `Caution:`. The match is case-insensitive and anchored at a sentence
     * start — the beginning of the string, or just after `.`, `!`, `?` or a newline — so the
     * word appearing mid-sentence ("use caution: it stains") is left alone.
     *
     * Returns the whole note as the first element and null as the second when there is no
     * caution sentence, so a caller can render both halves without a null check on the body.
     */
    fun cautionSplit(note: String?): Pair<String, String?> {
        val text = note?.trim().orEmpty()
        if (text.isEmpty()) return "" to null
        val match = CAUTION.find(text) ?: return text to null
        val start = match.range.first + match.groupValues[1].length
        val body = text.substring(0, start).trim().trimEnd(' ')
        val caution = text.substring(start).trim()
        return body to caution.ifEmpty { null }
    }

    private val CAUTION = Regex("""(^|[.!?\n]\s*)caution:""", RegexOption.IGNORE_CASE)
}

/** D94: a regional dex the user can switch to — one per bundled catalogue asset. */
data class Region(val id: String, val name: String, val classes: Set<TaxClass> = emptySet())

data class Ecosystem(
    val id: String,
    val regionId: String,
    val name: String,
    val sortOrder: Int,
)

enum class SightingSex {
    MALE, FEMALE, PAIR;

    companion object {
        fun fromStoredName(name: String?): SightingSex? = entries.firstOrNull { it.name == name }
    }
}

enum class InsectStage(val label: String) {
    LARVA("Larva"), ADULT("Adult");

    companion object {
        fun fromStoredName(name: String?): InsectStage? = entries.firstOrNull { it.name == name }
    }
}

/** The user's relationship to a species; exists once the species has a capture. */
data class Entry(
    val speciesId: String,
    val caughtAt: Long,
    val favoriteCaptureId: String? = null,
    val captureCount: Int,
    /** M46. */
    val preferOwnPhoto: Boolean = false,
)

/**
 * What the grid needs for one cell (M01/M02): identity, art, and whether it is caught.
 * Deliberately does not carry habitat/description prose — the grid never renders it.
 */
data class SpeciesSummary(
    val id: String,
    val regionId: String,
    val dexNumber: Int,
    val source: SpeciesSource,
    val detailsPending: Boolean,
    val commonName: String,
    val scientificName: String?,
    val taxClass: TaxClass,
    val kingdom: Kingdom,
    /** `EDIBLE` for the game animals D48 names; empty otherwise, and for every fungus (M35). */
    val uses: Set<SpeciesUse> = emptySet(),
    val silhouetteRes: String,
    val ecosystemIds: List<String>,
    val caughtAt: Long?,
    /** Relative path under `filesDir` of the chosen (else highest-rated) capture's thumbnail. */
    val thumbPath: String?,
    /** Optional external photo link. Covers use local illustrations or photos. */
    val imageUrl: String? = null,
    val captureCount: Int,
    /**
     * M46: the user has asked for their own photograph to lead this species' tile and hero
     * instead of the reference picture. Meaningless — and false — for an uncaught species.
     */
    val preferOwnPhoto: Boolean = false,
    /**
     * D36: the GBIF path this species sits on, for the hop count on Nearest Five. It lives
     * on the summary rather than the detail because the screen measures one species against
     * every other, and the summary list is the only place that already holds them all.
     */
    val lineage: Lineage = Lineage.Unknown,
    val sexingHint: String? = null,
    val sexTrackingOverride: Boolean? = null,
    val recordedSexes: Set<SightingSex> = emptySet(),
    val recordedInsectStages: Set<InsectStage> = emptySet(),
    val bestRatingHalfStars: Int? = null,
    val coverAspect: Float? = null,
    val coverShiny: Boolean = false,
    val coverRatingHalfStars: Int? = null,
    val coverFraming: PhotoFraming? = null,
    val coverCaptureId: String? = null,
    val shinyCount: Int = 0,
    val sketchId: String? = id.takeIf { source == SpeciesSource.CURATED },
) {
    val tracksSex: Boolean
        get() = kingdom == Kingdom.ANIMAL && (sexTrackingOverride ?: (sexingHint != null || recordedSexes.isNotEmpty()))

    val caught: Boolean get() = caughtAt != null
    val displayNumber: String get() = displayDexNumber(dexNumber, source, kingdom)
}

/**
 * D36: the taxonomic path GBIF gives for a species, blanks and all.
 *
 * A rank GBIF does not fill in stays null rather than being guessed at — its backbone gives
 * no class to any ray-finned fish and no order to any of our reptiles — and [TaxonDistance]
 * has a rule for a missing rank that only works if the gap is recorded honestly.
 *
 * Nothing here is the app's own [Kingdom] or [TaxClass]. These are Linnaean rank names
 * ("Animalia", "Aves"); [Kingdom] is the animal/plant/fungus split the meters count, and
 * [TaxClass] mixes real classes with growth forms on purpose (D12). Conflating them would
 * quietly break both.
 */
data class Lineage(
    val kingdom: String? = null,
    val phylum: String? = null,
    val taxonClass: String? = null,
    val order: String? = null,
    val family: String? = null,
) {
    /** Coarsest first, which is the order [TaxonDistance] walks them in. */
    val ranks: List<String?> get() = listOf(kingdom, phylum, taxonClass, order, family)

    /** False for a user-added species until its backfill: no rank is known at all. */
    val isKnown: Boolean get() = ranks.any { !it.isNullOrBlank() }

    companion object {
        val Unknown = Lineage()

        /** Depth of a species below Life, and so half of the maximum distance. */
        const val RANK_COUNT = 5

        private val RANK_NAMES = listOf("kingdom", "phylum", "class", "order", "family")

        fun rankNameAt(index: Int): String? = RANK_NAMES.getOrNull(index)
    }
}

/** Everything the detail screen renders about one species (M04/M05). */
data class SpeciesDetail(
    val summary: SpeciesSummary,
    val habitatText: String?,
    val description: String?,
    val imageUrl: String?,
    val infoUrl: String?,
    val imageAttribution: String?,
    /** The curated note, with any `Caution:` sentence. Null when there is nothing to say. */
    val usesNote: String? = null,
    val userEditedFields: List<String>,
    /** D34: the cells this species shades on the range map. Empty means no map is drawn. */
    val rangeCells: List<Int> = emptyList(),
)

/**
 * The shared world outline every species' range map is drawn over (D34).
 *
 * One bit per cell of a [width] x [height] equirectangular grid, row-major from the
 * north-west corner, land set. It is region-level because it is the same world every time —
 * the whole point of the design is that only the shading differs between species.
 */
data class RangeGrid(
    val width: Int,
    val height: Int,
    val land: List<Boolean>,
) {
    val isUsable: Boolean get() = width > 0 && height > 0 && land.size == width * height

    companion object {
        val Empty = RangeGrid(0, 0, emptyList())

        /**
         * Decodes the asset's base64 bitmask. Anything malformed decodes to [Empty] rather
         * than throwing: a map is an ornament on the detail screen, and no ornament is ever
         * worth taking down the screen that carries the user's own photographs.
         */
        fun fromMask(mask: String?, width: Int, height: Int): RangeGrid {
            if (mask.isNullOrBlank() || width <= 0 || height <= 0) return Empty
            // java.util.Base64, not android.util.Base64: nothing in `domain/` may touch
            // Android, and the Android one is a stub in unit tests that throws rather than
            // decoding. minSdk is 29, so this is available everywhere the app runs.
            val bytes = runCatching { java.util.Base64.getDecoder().decode(mask) }
                .getOrNull() ?: return Empty
            val cells = width * height
            if (bytes.size < (cells + 7) / 8) return Empty
            return RangeGrid(
                width = width,
                height = height,
                land = List(cells) { cell ->
                    bytes[cell / 8].toInt() shr (cell % 8) and 1 == 1
                },
            )
        }
    }
}

/**
 * One meter. [caught] / [total] counts the curated catalogue plus every species the user
 * added and caught (D29); [userAdded] says how many of the caught ones are the user's own,
 * which is a breakdown of the numerator rather than an addendum beside it.
 */
data class Meter(
    val caught: Int,
    val total: Int,
    val userAdded: Int = 0,
) {
    operator fun plus(other: Meter) = Meter(
        caught + other.caught, total + other.total, userAdded + other.userAdded,
    )

    val fraction: Float get() = if (total == 0) 0f else caught.toFloat() / total.toFloat()
}

/** One ecosystem's row on the Stats screen: each kingdom is counted separately (D13). */
data class EcosystemProgress(
    val ecosystem: Ecosystem,
    val animals: Meter,
    val fungi: Meter = Meter(0, 0, 0),
    val cacti: Meter = Meter(0, 0, 0),
) {
    val nonAnimals: Meter get() = fungi + cacti
}

/**
 * Derived, never stored (DESIGN.md §2 "Dex"). Shared by the grid header and Stats (6.3).
 *
 * D134 combines the non-animal groups for display while retaining the source counts.
 */
data class DexProgress(
    val regionId: String,
    /** Read from the `regions` table, so no screen has to guess a label from an id. */
    val regionName: String,
    val animals: Meter,
    val perClass: List<Pair<TaxClass, Meter>>,
    val perEcosystem: List<EcosystemProgress>,
    val fungi: Meter = Meter(0, 0, 0),
    val cacti: Meter = Meter(0, 0, 0),
) {
    /** Every kingdom together — what "is there anything to show yet" asks. */
    val totalSpecies: Int get() = animals.total + fungi.total + cacti.total
    val caughtCount: Int get() = animals.caught + fungi.caught + cacti.caught
    val userAddedCount: Int get() = animals.userAdded + fungi.userAdded + cacti.userAdded

    val nonAnimals: Meter get() = fungi + cacti

    fun meterFor(kingdom: Kingdom): Meter =
        if (kingdom == Kingdom.ANIMAL) animals else nonAnimals

    companion object {
        val Empty = DexProgress("", "", Meter(0, 0, 0), emptyList(), emptyList())
    }
}
