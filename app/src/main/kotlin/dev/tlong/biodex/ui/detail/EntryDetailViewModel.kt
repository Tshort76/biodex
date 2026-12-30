package dev.tlong.biodex.ui.detail

import dev.tlong.biodex.domain.CoverChoice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.tlong.biodex.AppContainer
import dev.tlong.biodex.data.net.LookupOutcome
import dev.tlong.biodex.data.net.SpeciesLookupRepository
import dev.tlong.biodex.data.photo.CaptureRegistrar
import dev.tlong.biodex.data.photo.PhotoGateway
import dev.tlong.biodex.data.place.PlaceGazetteer
import dev.tlong.biodex.data.repo.DexRepository
import dev.tlong.biodex.domain.Coordinates
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.domain.TaxClass
import dev.tlong.biodex.media.NetworkMonitor
import dev.tlong.biodex.ui.addspecies.AddSpeciesDraftHolder
import dev.tlong.biodex.ui.capture.CaptureWorkflow
import dev.tlong.biodex.ui.capture.PickedPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** D76: what a Capture! from the entry came to. */
sealed interface CaptureEvent {
    /** Recorded. [isFirst] plays the unlock reveal; a repeat gets the "+1 photo" chip (M09). */
    data class Captured(val isFirst: Boolean, val personalBest: Int?) : CaptureEvent

    /** The photo could not be read into a thumbnail; nothing was saved. */
    data object Unreadable : CaptureEvent
}

class EntryDetailViewModel(
    repository: DexRepository,
    private val networkMonitor: NetworkMonitor,
    private val lookups: SpeciesLookupRepository,
    private val drafts: AddSpeciesDraftHolder,
    private val speciesId: String,
    private val registrar: CaptureRegistrar,
    private val photos: PhotoGateway,
    gazetteer: PlaceGazetteer = PlaceGazetteer.None,
) : ViewModel() {

    val uiState: StateFlow<EntryDetailUiState> = entryDetailUiState(
        detail = repository.speciesDetail(speciesId),
        ecosystems = repository.ecosystems(),
        captures = repository.captures(speciesId),
        progress = repository.dexProgress(),
        online = networkMonitor.online,
        rangeGrid = repository.rangeGrid(),
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EntryDetailUiState(),
    )

    data class SightingPrompt(val photo: PickedPhoto, val tracksSex: Boolean, val tracksInsectStage: Boolean)

    private val awaitingSighting = MutableStateFlow<SightingPrompt?>(null)
    val sightingPrompt: StateFlow<SightingPrompt?> = awaitingSighting
    val workflow = CaptureWorkflow(viewModelScope, registrar, gazetteer, repository.placeLabels())
    private val captures = Channel<CaptureEvent>(Channel.BUFFERED)
    val captureEvents = captures.receiveAsFlow()

    fun onPhotoPicked(picked: PickedPhoto) {
        viewModelScope.launch {
            // A picker result can arrive before the detail has reloaded after rotation.
            val detail = uiState.first { !it.loading }.detail
            if (detail == null) {
                registrar.releaseUnusedGrant(picked.uri)
                return@launch
            }
            awaitingSighting.value = SightingPrompt(
                picked,
                detail.summary.tracksSex,
                detail.summary.taxClass == TaxClass.INSECT,
            )
        }
    }

    fun onSightingSelected(metadata: SightingMetadata) {
        val picked = awaitingSighting.value?.photo ?: return
        awaitingSighting.value = null
        workflow.register(
            picked, speciesId, metadata,
            located = {
                val facts = withContext(Dispatchers.IO) { photos.readExif(picked.uri) }
                Coordinates.from(facts.lat, facts.lng) != null
            },
            onSaved = { captures.send(CaptureEvent.Captured(it.isFirst, it.personalBest)) },
            onUnreadable = { captures.send(CaptureEvent.Unreadable) },
        )
    }

    fun onSightingPromptDismissed() {
        val picked = awaitingSighting.value?.photo ?: return
        awaitingSighting.value = null
        viewModelScope.launch { registrar.releaseUnusedGrant(picked.uri) }
    }

    private val backfills = Channel<String>(Channel.BUFFERED)

    /** M20: emits a draft id when a details-pending entry's lookup came back with something. */
    val backfillEvents = backfills.receiveAsFlow()

    private var opened = false

    fun onOpened() {
        if (opened) return
        opened = true
        viewModelScope.launch { maybeBackfill() }
    }

    fun onChooseCover(choice: CoverChoice) {
        viewModelScope.launch { registrar.setCover(speciesId, choice) }
    }

    /** Backfill only proposes changes. A missing lineage also qualifies for Nearest. */
    private suspend fun maybeBackfill() {
        val detail = uiState.first { !it.loading }.detail ?: return
        if (!detail.summary.detailsPending && detail.summary.lineage.isKnown) return
        if (!networkMonitor.online.value) return
        val outcome = lookups.lookup(detail.summary.commonName)
        if (outcome !is LookupOutcome.Resolved) return
        backfills.send(
            drafts.put(
                typedName = detail.summary.commonName,
                backfillSpeciesId = speciesId,
                prefetched = outcome,
            ),
        )
    }

    companion object {
        fun factory(container: AppContainer, speciesId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    EntryDetailViewModel(
                        repository = container.dexRepository,
                        networkMonitor = container.networkMonitor,
                        lookups = container.speciesLookupRepository,
                        drafts = container.addSpeciesDrafts,
                        speciesId = speciesId,
                        registrar = container.captureRegistrar,
                        photos = container.photoGateway,
                        gazetteer = container.placeGazetteer,
                    )
                }
            }
    }
}
