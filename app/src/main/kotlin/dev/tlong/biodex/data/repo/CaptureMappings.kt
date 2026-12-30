package dev.tlong.biodex.data.repo

import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.data.db.AppDatabase
import dev.tlong.biodex.data.db.CaptureEntity
import dev.tlong.biodex.data.db.SpeciesEntity
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.Coordinates
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.Kingdom
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.PhotoReference
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.domain.TaxClass

/** Both registration and archive restore validate tags against the destination species. */
internal suspend fun AppDatabase.validatedCapture(capture: Capture): CaptureEntity {
    val row = capture.toEntity()
    if (row.sex == null && row.insectStage == null) return row
    return row.forSpecies(speciesDao().speciesOnceById(row.speciesId))
}

internal fun CaptureEntity.forSpecies(species: SpeciesEntity?) = copy(
    sex = sex?.takeIf { species?.kingdom == Kingdom.ANIMAL },
    insectStage = insectStage?.takeIf { species?.taxClass == TaxClass.INSECT },
)

internal fun Capture.toEntity() = CaptureEntity(
    id = id,
    speciesId = speciesId,
    photoUri = photoUri,
    thumbPath = thumbPath,
    localCopyPath = localCopyPath,
    takenAt = takenAt,
    lat = lat,
    lng = lng,
    locationLabel = locationLabel,
    note = note,
    createdAt = createdAt,
    sex = sex?.name,
    insectStage = insectStage?.name,
    ratingHalfStars = ratingHalfStars,
    shiny = metadata.shiny,
    framing = metadata.framing?.takeIf { photo != null }?.encode(),
)

internal fun CaptureEntity.toDomain() = Capture(
    id = id,
    speciesId = speciesId,
    photo = photoUri?.let { PhotoReference(it, thumbPath, localCopyPath) },
    takenAt = takenAt,
    coordinates = Coordinates.from(lat, lng),
    locationLabel = locationLabel,
    note = note,
    createdAt = createdAt,
    metadata = SightingMetadata(
        sex = SightingSex.fromStoredName(sex),
        insectStage = InsectStage.fromStoredName(insectStage),
        rating = PhotoRating.from(ratingHalfStars),
        shiny = shiny,
        framing = PhotoFraming.decode(framing).takeIf { photoUri != null },
    ),
)
