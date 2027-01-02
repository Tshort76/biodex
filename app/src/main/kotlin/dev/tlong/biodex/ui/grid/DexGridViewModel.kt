package dev.tlong.biodex.ui.grid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.tlong.biodex.AppContainer
import dev.tlong.biodex.data.photo.CoverDimensions
import dev.tlong.biodex.data.repo.ALL_REGIONS_ID
import dev.tlong.biodex.data.repo.DexRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import dev.tlong.biodex.data.settings.AppSettings
import dev.tlong.biodex.domain.Region
import dev.tlong.biodex.domain.TaxClass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Owns the grid inputs and shares the result of [dexGridUiState] with the screen. */
class DexGridViewModel(
    private val repository: DexRepository,
    private val settings: AppSettings,
    dimensions: CoverDimensions,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filters = MutableStateFlow(DexGridFilters())

    // D47: the grid reopens in the order last picked from its Sort menu.
    private val sort = settings.dexSort.map(::dexSortFromWireName)

    val uiState: StateFlow<DexGridUiState> = dexGridUiState(
        species = repository.speciesSummaries().map { rows ->
            rows.map { dimensions.withAspect(it) }
        }.flowOn(Dispatchers.IO),
        progress = repository.dexProgress(),
        query = query,
        filters = filters,
        sort = sort,
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DexGridUiState(),
    )


    fun clearFilters() {
        query.value = ""
        filters.value = DexGridFilters()
        onRegion(ALL_REGIONS_ID)
    }

    fun revealCapture(taxClass: TaxClass, hasShiny: Boolean): DexGridFilters {
        query.value = ""
        filters.update { it.afterCapture(taxClass, hasShiny) }
        return filters.value
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onFilters(value: DexGridFilters) {
        filters.value = value
    }

    fun onSort(value: DexSort) {
        settings.setDexSort(value.wireName)
    }

    val showcase = settings.showcase

    fun onShowcase(enabled: Boolean) = settings.setShowcase(enabled)

    val regions: StateFlow<List<Region>> = repository.regions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeRegion: StateFlow<String> = settings.activeRegion

    fun onRegion(regionId: String) {
        if (regionId == settings.activeRegion.value) return
        settings.setActiveRegion(regionId)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DexGridViewModel(container.dexRepository, container.settings, CoverDimensions(container.appContext.filesDir))
            }
        }
    }
}
