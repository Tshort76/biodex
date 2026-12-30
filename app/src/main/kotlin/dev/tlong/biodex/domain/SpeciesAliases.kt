package dev.tlong.biodex.domain

// Common group names help find a candidate. They never authorize a merge.
private val butterflyNames = listOf(
    "Cramer's Eighty-eight", "Eighty eight butterfly", "88 butterfly", "Mariposa 88",
    "Mariposa ochenta y ocho",
)

internal val SpeciesSummary.aliases: List<String>
    get() = if (id == "ar-clymena-eighty-eight") butterflyNames else emptyList()
