package dev.tlong.biodex.domain

sealed interface CoverChoice {
    data object Sketch : CoverChoice
    data object HighestRated : CoverChoice
    data class Sighting(val captureId: String) : CoverChoice
}
