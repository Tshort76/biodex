package dev.tlong.biodex.domain

data class Coordinates(val lat: Double, val lng: Double) {
    init {
        require(lat in -90.0..90.0 && lng in -180.0..180.0)
    }

    companion object {
        fun from(lat: Double?, lng: Double?): Coordinates? =
            if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0)
                Coordinates(lat, lng)
            else null
    }
}

/** A lost gallery grant still has a URI. Unlinking removes the entire reference. */
data class PhotoReference(val uri: String, val thumbPath: String?, val localCopyPath: String? = null)

@JvmInline
value class PhotoRating private constructor(val halfStars: Int) {
    companion object {
        fun from(value: Int?): PhotoRating? = validRatingHalfStars(value)?.let(::PhotoRating)
    }
}

data class SightingMetadata(
    val sex: SightingSex? = null,
    val insectStage: InsectStage? = null,
    val rating: PhotoRating? = null,
    val framing: PhotoFraming? = null,
    val shiny: Boolean = false,
)

data class Capture(
    val id: String,
    val speciesId: String,
    val photo: PhotoReference?,
    val takenAt: Long,
    val coordinates: Coordinates? = null,
    val locationLabel: String? = null,
    val note: String? = null,
    val createdAt: Long,
    val metadata: SightingMetadata = SightingMetadata(),
) {
    val photoUri get() = photo?.uri
    val thumbPath get() = photo?.thumbPath
    val localCopyPath get() = photo?.localCopyPath
    val lat get() = coordinates?.lat
    val lng get() = coordinates?.lng
    val sex get() = metadata.sex
    val insectStage get() = metadata.insectStage
    val ratingHalfStars get() = metadata.rating?.halfStars
}
