package dev.tlong.biodex.ui.photoviewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.tlong.biodex.AppContainer
import dev.tlong.biodex.data.photo.CaptureRegistrar
import dev.tlong.biodex.data.photo.CaptureStore
import dev.tlong.biodex.data.repo.DexRepository
import dev.tlong.biodex.domain.Capture
import dev.tlong.biodex.domain.InsectStage
import dev.tlong.biodex.domain.PhotoFraming
import dev.tlong.biodex.domain.PhotoRating
import dev.tlong.biodex.domain.SightingSex
import dev.tlong.biodex.domain.SpeciesDetail
import dev.tlong.biodex.ui.detail.capturesInSightingOrder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class SightingPages(val captures: List<Capture>, val detail: SpeciesDetail? = null)

internal class PhotoViewerViewModel(
    repository: DexRepository,
    private val registrar: CaptureRegistrar,
    private val store: CaptureStore,
    initialCaptureId: String,
) : ViewModel() {

    val sightings = flow {
        val speciesId = repository.capture(initialCaptureId).first()?.speciesId
        if (speciesId == null) {
            emit(SightingPages(emptyList()))
            return@flow
        }
        emitAll(
            combine(repository.captures(speciesId), repository.speciesDetail(speciesId)) { captures, detail ->
                SightingPages(capturesInSightingOrder(captures), detail)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun setInsectStage(captureId: String, insectStage: InsectStage?) {
        viewModelScope.launch { store.setCaptureInsectStage(captureId, insectStage) }
    }

    fun setShiny(captureId: String, shiny: Boolean) {
        viewModelScope.launch { store.setShiny(captureId, shiny) }
    }

    fun setSex(captureId: String, sex: SightingSex?) {
        viewModelScope.launch { store.setCaptureSex(captureId, sex) }
    }

    fun setFraming(captureId: String, framing: PhotoFraming?) {
        viewModelScope.launch { store.setFraming(captureId, framing) }
    }

    fun setRating(captureId: String, halfStars: Int) {
        val rating = PhotoRating.from(halfStars) ?: return
        viewModelScope.launch { store.setCaptureRating(captureId, rating) }
    }

    fun relink(captureId: String, newUri: String, onRelinked: () -> Unit) {
        viewModelScope.launch {
            if (registrar.relink(captureId, newUri)) onRelinked()
        }
    }

    companion object {
        fun factory(container: AppContainer, captureId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    PhotoViewerViewModel(
                        repository = container.dexRepository,
                        store = container.captureStore,
                        registrar = container.captureRegistrar,
                        initialCaptureId = captureId,
                    )
                }
            }
    }
}
