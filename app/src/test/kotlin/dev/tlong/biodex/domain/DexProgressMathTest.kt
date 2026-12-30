package dev.tlong.biodex.domain

import dev.tlong.biodex.domain.DexProgressMath.MembershipRow
import dev.tlong.biodex.domain.DexProgressMath.SpeciesRow
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M15 and D9 as revised by D29: the counting rules that the grid header and the Stats screen
 * both read. A caught species the user added counts like any other, on both sides of every
 * fraction it belongs to.
 */
class DexProgressMathTest {

    private fun curated(id: String, taxClass: TaxClass, caught: Boolean) =
        SpeciesRow(id, SpeciesSource.CURATED, taxClass, taxClass.kingdom, caught)

    private fun user(id: String, taxClass: TaxClass, caught: Boolean = true) =
        SpeciesRow(id, SpeciesSource.USER, taxClass, taxClass.kingdom, caught)

    private val ecosystems = listOf(
        Ecosystem("riparian-wetland", "pacific", "Riparian & Wetland", 4),
        Ecosystem("coastal-rainforest", "pacific", "Coastal Rainforest", 1),
        Ecosystem("high-desert", "pacific", "High Desert & Sagebrush", 5),
    )

    @Test
    fun `cacti count independently and contribute to collection totals`() {
        val progress = DexProgressMath.compute(
            "pacific", "Pacific", listOf(user("pear", TaxClass.CACTUS)),
            listOf(MembershipRow("pear", "high-desert")), ecosystems,
        )
        assertEquals(Meter(1, 1, 1), progress.cacti)
        assertEquals(progress.cacti, progress.perEcosystem.last().cacti)
        assertEquals(0, progress.animals.total + progress.fungi.total)
        assertEquals(1, progress.caughtCount)
        assertEquals(1, progress.totalSpecies)
        assertEquals(1, progress.userAddedCount)
    }

    @Test
    fun `the overall meter counts the user's own species inside the fraction`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(
                curated("heron", TaxClass.BIRD, caught = true),
                curated("owl", TaxClass.BIRD, caught = false),
                curated("coyote", TaxClass.MAMMAL, caught = true),
                user("user-1", TaxClass.BIRD),
                user("user-2", TaxClass.BIRD),
            ),
            memberships = emptyList(),
            ecosystems = emptyList(),
        )

        // D29: three curated animals plus the two the user added is a denominator of five,
        // and their two catches are in the numerator with the heron and the coyote.
        assertEquals(5, progress.totalSpecies)
        assertEquals(4, progress.caughtCount)
        assertEquals(2, progress.userAddedCount)
    }

    @Test
    fun `an added species not yet caught is a target - denominator, not numerator (D70)`() {
        // D69 makes this the normal case: the owner adds a species they expect to find on a
        // trip. It is unfound, and the meter says so, exactly as for a catalogue species.
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(
                curated("heron", TaxClass.BIRD, caught = true),
                user("wren", TaxClass.BIRD, caught = false),
            ),
            memberships = listOf(MembershipRow("wren", "coastal-rainforest")),
            ecosystems = listOf(Ecosystem("coastal-rainforest", "pacific", "Coastal Rainforest", 1)),
        )

        assertEquals(Meter(caught = 1, total = 2, userAdded = 0), progress.animals)
        val rainforest = progress.perEcosystem.single()
        assertEquals(
            "the ecosystem it was tagged to counts it too, and nobody's catch yet",
            Meter(caught = 0, total = 1, userAdded = 0),
            rainforest.animals,
        )
    }

    @Test
    fun `every kingdom gets its own meter, including the fungi`() {
        // Regression. DexProgress.fungi and EcosystemProgress.fungi were added with a
        // Meter(0,0,0) default so that callers written before the third kingdom still
        // compiled -- and compute() was one of those callers. Nothing failed: the Stats
        // screen read a meter nobody filled and drew no fungi at all, which looks exactly
        // like a catalogue with no fungi in it. A default that keeps a caller compiling is
        // a default that hides a caller that should have been updated.
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(
                curated("heron", TaxClass.BIRD, caught = true),
                curated("owl", TaxClass.BIRD, caught = false),
                curated("chanterelle", TaxClass.MUSHROOM, caught = true),
                curated("conk", TaxClass.BRACKET, caught = false),
            ),
            memberships = listOf(
                MembershipRow("chanterelle", "coastal-rainforest"),
                MembershipRow("conk", "coastal-rainforest"),
            ),
            ecosystems = ecosystems,
        )

        assertEquals(Meter(caught = 1, total = 2, userAdded = 0), progress.fungi)
        assertEquals(Meter(caught = 1, total = 2, userAdded = 0), progress.animals)
        assertEquals(4, progress.totalSpecies)

        val rainforest = progress.perEcosystem.single { it.ecosystem.id == "coastal-rainforest" }
        assertEquals(Meter(caught = 1, total = 2, userAdded = 0), rainforest.fungi)
    }

    @Test
    fun `class meters count user-added species inside the fraction`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(
                curated("heron", TaxClass.BIRD, caught = true),
                curated("owl", TaxClass.BIRD, caught = false),
                user("user-1", TaxClass.BIRD),
            ),
            memberships = emptyList(),
            ecosystems = emptyList(),
        )

        val birds = progress.perClass.single { it.first == TaxClass.BIRD }.second
        assertEquals(Meter(caught = 2, total = 3, userAdded = 1), birds)
    }

    @Test
    fun `a class with no species at all is omitted`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(curated("heron", TaxClass.BIRD, caught = true)),
            memberships = emptyList(),
            ecosystems = emptyList(),
        )

        assertEquals(listOf(TaxClass.BIRD), progress.perClass.map { it.first })
    }

    @Test
    fun `a multi-ecosystem species counts in every one of its ecosystems`() {
        // D9: this is why ecosystem totals sum past the catalogue size.
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(
                curated("coyote", TaxClass.MAMMAL, caught = true),
                curated("heron", TaxClass.BIRD, caught = false),
            ),
            memberships = listOf(
                MembershipRow("coyote", "high-desert"),
                MembershipRow("coyote", "coastal-rainforest"),
                MembershipRow("heron", "riparian-wetland"),
            ),
            ecosystems = ecosystems,
        )

        val byId = progress.perEcosystem.associate { it.ecosystem.id to it.animals }
        assertEquals(Meter(1, 1, 0), byId.getValue("high-desert"))
        assertEquals(Meter(1, 1, 0), byId.getValue("coastal-rainforest"))
        assertEquals(Meter(0, 1, 0), byId.getValue("riparian-wetland"))
        // Two species, but three ecosystem slots filled.
        assertEquals(3, byId.values.sumOf { it.total })
    }

    @Test
    fun `a tagged user-added species counts inside its ecosystem's fraction`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(
                curated("heron", TaxClass.BIRD, caught = true),
                curated("owl", TaxClass.BIRD, caught = false),
                user("user-1", TaxClass.BIRD),
            ),
            memberships = listOf(
                MembershipRow("heron", "riparian-wetland"),
                MembershipRow("owl", "riparian-wetland"),
                MembershipRow("user-1", "riparian-wetland"),
            ),
            ecosystems = ecosystems,
        )

        val wetland = progress.perEcosystem.single { it.ecosystem.id == "riparian-wetland" }.animals
        assertEquals(Meter(caught = 2, total = 3, userAdded = 1), wetland)
    }

    @Test
    fun `ecosystems come back in sort order, including empty ones`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = emptyList(),
            memberships = emptyList(),
            ecosystems = ecosystems,
        )

        assertEquals(
            listOf("coastal-rainforest", "riparian-wetland", "high-desert"),
            progress.perEcosystem.map { it.ecosystem.id },
        )
        assertEquals(Meter(0, 0, 0), progress.perEcosystem.first().animals)
    }

    @Test
    fun `a duplicated join row cannot inflate a meter`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(curated("coyote", TaxClass.MAMMAL, caught = true)),
            memberships = listOf(
                MembershipRow("coyote", "high-desert"),
                MembershipRow("coyote", "high-desert"),
            ),
            ecosystems = ecosystems,
        )

        val desert = progress.perEcosystem.single { it.ecosystem.id == "high-desert" }.animals
        assertEquals(Meter(1, 1, 0), desert)
    }

    @Test
    fun `a membership pointing at a deleted species is ignored`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(curated("coyote", TaxClass.MAMMAL, caught = true)),
            memberships = listOf(
                MembershipRow("coyote", "high-desert"),
                MembershipRow("ghost", "high-desert"),
            ),
            ecosystems = ecosystems,
        )

        assertEquals(
            Meter(1, 1, 0),
            progress.perEcosystem.single { it.ecosystem.id == "high-desert" }.animals,
        )
    }

    @Test
    fun `an empty dex is all zeroes rather than a divide by zero`() {
        val progress = DexProgressMath.compute("pacific", "Pacific USA", emptyList(), emptyList(), emptyList())

        assertEquals(0, progress.totalSpecies)
        assertEquals(0f, progress.animals.fraction, 0f)
        assertEquals(0f, progress.fungi.fraction, 0f)
    }

    @Test
    fun `display numbers render curated animals, curated fungi and user-added differently`() {
        assertEquals("#021", displayDexNumber(21, SpeciesSource.CURATED, Kingdom.ANIMAL))
        assertEquals("#120", displayDexNumber(120, SpeciesSource.CURATED, Kingdom.ANIMAL))
        assertEquals("F001", displayDexNumber(4001, SpeciesSource.CURATED, Kingdom.FUNGUS))
        assertEquals("F030", displayDexNumber(4030, SpeciesSource.CURATED, Kingdom.FUNGUS))
        assertEquals("U01", displayDexNumber(9001, SpeciesSource.USER, Kingdom.ANIMAL))
        assertEquals("U12", displayDexNumber(9012, SpeciesSource.USER, Kingdom.FUNGUS))
        // D96: a merged user species keeps its U-number on the catalogue row it became.
        assertEquals("U07", displayDexNumber(9007, SpeciesSource.CURATED, Kingdom.ANIMAL))
    }

    @Test
    fun `the stored number applies the kingdom's base to the asset's per-kingdom number`() {
        assertEquals(47, storedDexNumber(Kingdom.ANIMAL, 47))
        assertEquals(4007, storedDexNumber(Kingdom.FUNGUS, 7))
        // The round trip is what keeps the grid's order and the cell's label consistent.
        assertEquals(
            "F007",
            displayDexNumber(storedDexNumber(Kingdom.FUNGUS, 7), SpeciesSource.CURATED, Kingdom.FUNGUS),
        )
    }

    // -----------------------------------------------------------------------
    // The kingdoms are counted separately (D13). The property that matters most is the
    // first one: adding plants must leave every animal number exactly where it was.
    // -----------------------------------------------------------------------

    @Test
    fun `fungi do not touch the animal meter`() {
        val animalsOnly = listOf(
            curated("heron", TaxClass.BIRD, caught = true),
            curated("owl", TaxClass.BIRD, caught = false),
            curated("coyote", TaxClass.MAMMAL, caught = true),
        )
        val memberships = listOf(
            MembershipRow("heron", "riparian-wetland"),
            MembershipRow("owl", "riparian-wetland"),
            MembershipRow("chanterelle", "riparian-wetland"),
        )
        val before = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = animalsOnly,
            memberships = memberships,
            ecosystems = ecosystems,
        )
        val after = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = animalsOnly + listOf(
                curated("chanterelle", TaxClass.MUSHROOM, caught = true),
                curated("conk", TaxClass.BRACKET, caught = false),
            ),
            memberships = memberships,
            ecosystems = ecosystems,
        )

        assertEquals(before.animals, after.animals)
        assertEquals(
            before.perEcosystem.map { it.animals },
            after.perEcosystem.map { it.animals },
        )
        assertEquals(Meter(1, 2, 0), after.fungi)
    }

    @Test
    fun `each kingdom counts its own user-added species and no other kingdom's`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(
                curated("heron", TaxClass.BIRD, caught = true),
                curated("owl", TaxClass.BIRD, caught = false),
                curated("chanterelle", TaxClass.MUSHROOM, caught = true),
                curated("conk", TaxClass.BRACKET, caught = false),
                curated("puffball", TaxClass.OTHER_FUNGUS, caught = false),
                user("user-bird", TaxClass.BIRD),
                user("user-mushroom", TaxClass.MUSHROOM),
            ),
            memberships = emptyList(),
            ecosystems = emptyList(),
        )

        assertEquals(Meter(caught = 2, total = 3, userAdded = 1), progress.animals)
        assertEquals(Meter(caught = 2, total = 4, userAdded = 1), progress.fungi)
        // One number, both kingdoms — the "2 of your own" line (D29).
        assertEquals(2, progress.userAddedCount)
        assertEquals(7, progress.totalSpecies)
    }

    @Test
    fun `an ecosystem row counts its fungi beside its animals, never mixed in`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = listOf(
                curated("heron", TaxClass.BIRD, caught = true),
                curated("owl", TaxClass.BIRD, caught = false),
                curated("chanterelle", TaxClass.MUSHROOM, caught = true),
                user("user-conk", TaxClass.BRACKET),
            ),
            memberships = listOf(
                MembershipRow("heron", "riparian-wetland"),
                MembershipRow("owl", "riparian-wetland"),
                MembershipRow("chanterelle", "riparian-wetland"),
                MembershipRow("user-conk", "riparian-wetland"),
            ),
            ecosystems = ecosystems,
        )

        val wetland = progress.perEcosystem.single { it.ecosystem.id == "riparian-wetland" }
        assertEquals(Meter(caught = 1, total = 2, userAdded = 0), wetland.animals)
        // The user's conk joins the chanterelle in the fungal fraction (D29); it stays out
        // of the animal one, which is the "never mixed in" half of this test.
        assertEquals(Meter(caught = 2, total = 2, userAdded = 1), wetland.fungi)
    }

    @Test
    fun `the region name comes through for the header pill`() {
        val progress = DexProgressMath.compute(
            regionId = "pacific",
            regionName = "Pacific USA",
            species = emptyList(),
            memberships = emptyList(),
            ecosystems = emptyList(),
        )

        assertEquals("Pacific USA", progress.regionName)
    }

    // -----------------------------------------------------------------------
    // S09's caution rule, shared by the detail screen and the confirm card.
    // -----------------------------------------------------------------------

    @Test
    fun `a note with no caution comes back whole`() {
        val (body, caution) = UsesNote.cautionSplit("Berries, late summer; cook before eating.")
        assertEquals("Berries, late summer; cook before eating.", body)
        assertEquals(null, caution)
    }

    @Test
    fun `a caution sentence is split off from the rest of the note`() {
        val (body, caution) = UsesNote.cautionSplit(
            "Berries, late summer. Caution: raw berries are toxic.",
        )
        assertEquals("Berries, late summer.", body)
        assertEquals("Caution: raw berries are toxic.", caution)
    }

    @Test
    fun `a note that is nothing but a caution has an empty body`() {
        val (body, caution) = UsesNote.cautionSplit("caution: recorded as poisonous.")
        assertEquals("", body)
        assertEquals("caution: recorded as poisonous.", caution)
    }

    @Test
    fun `the word caution mid-sentence is not a caution sentence`() {
        val note = "Leaves sting on contact, so use caution: gloves help."
        val (body, caution) = UsesNote.cautionSplit(note)
        assertEquals(note, body)
        assertEquals(null, caution)
    }

    @Test
    fun `a null or blank note splits into nothing`() {
        assertEquals("" to null, UsesNote.cautionSplit(null))
        assertEquals("" to null, UsesNote.cautionSplit("   "))
    }
}
