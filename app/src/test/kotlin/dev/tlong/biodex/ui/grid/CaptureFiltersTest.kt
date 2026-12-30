package dev.tlong.biodex.ui.grid

import dev.tlong.biodex.domain.TaxClass
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureFiltersTest {
    @Test fun onlyConflictingFiltersAreCleared() {
        val birds = DexGridFilters(CaughtFilter.UNCAUGHT, TaxClass.BIRD)
        assertEquals(DexGridFilters(taxClass = TaxClass.BIRD), birds.afterCapture(TaxClass.BIRD))
        assertEquals(DexGridFilters(), birds.afterCapture(TaxClass.FISH))
        val caught = birds.copy(caught = CaughtFilter.CAUGHT)
        assertEquals(caught, caught.afterCapture(TaxClass.BIRD))
        assertEquals(DexGridFilters(CaughtFilter.CAUGHT), caught.afterCapture(TaxClass.FISH))
    }
}
