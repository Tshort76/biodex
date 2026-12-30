package dev.tlong.biodex.ui.identify

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.tlong.biodex.AppContainer
import dev.tlong.biodex.data.net.LookupOutcome
import dev.tlong.biodex.data.net.SpeciesLookupRepository
import dev.tlong.biodex.data.photo.CaptureRegistrar
import dev.tlong.biodex.data.photo.PhotoGateway
import dev.tlong.biodex.data.photo.PlaceNamer
import dev.tlong.biodex.data.place.PlaceGazetteer
import dev.tlong.biodex.data.repo.DexRepository
import dev.tlong.biodex.domain.Coordinates
import dev.tlong.biodex.domain.PlaceAnswer
import dev.tlong.biodex.domain.SightingMetadata
import dev.tlong.biodex.media.NetworkMonitor
import dev.tlong.biodex.ui.capture.CaptureWorkflow
import dev.tlong.biodex.ui.capture.PickedPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** D78: where the Identify screen sends the user next. */
sealed interface IdentifyEvent {
    /** Recorded against a species the dex held. [isFirst] plays the reveal (M09). */
    data class Captured(val speciesId: String, val isFirst: Boolean, val personalBest: Int?) : IdentifyEvent

    /**
     * The name is new to the dex: the add card takes it, with this photo and its place (Q02),
     * and the lookup this screen already ran (D88).
     */
    data class Add(
        val name: String,
        val photo: PickedPhoto,
        val place: PlaceAnswer?,
        val prefetched: LookupOutcome? = null,
    ) : IdentifyEvent

    data object Unreadable : IdentifyEvent
}

/**
 * D78. The state function plus `stateIn`, and the two writes-in-waiting a photo can end in.
 * Both need the photo's place, so the place is settled first — read from the EXIF when the
 * screen opens, and asked for (D64) only when an action needs it and the photo had none.
 */
class IdentifyViewModel(
    private val repository: DexRepository,
    private val registrar: CaptureRegistrar,
    private val photos: PhotoGateway,
    private val photo: PickedPhoto,
    private val gazetteer: PlaceGazetteer = PlaceGazetteer.None,
    private val lookups: SpeciesLookupRepository,
    private val network: NetworkMonitor,
    private val placeNamer: PlaceNamer = PlaceNamer.None,
    savedState: SavedStateHandle,
    autoOpenLens: Boolean,
) : ViewModel() {

    private val query = MutableStateFlow("")

    /** D90: the name asked about online, numbered so asking again after a failure runs again. */
    private val asked = MutableStateFlow<Pair<String, Int>?>(null)
    private val selectedId = MutableStateFlow<String?>(null)

    internal val lens = LensHandoff(savedState, photo.shared, autoOpenLens)
    val workflow = CaptureWorkflow(viewModelScope, registrar, gazetteer, repository.placeLabels())

    /** Null while the EXIF read runs; then whether the photo carries coordinates. */
    private val located = MutableStateFlow<Boolean?>(null)

    /** D92: the question to copy for Lens — null until the photo's place is named, or when it has none. */
    private val _lensPrompt = MutableStateFlow<String?>(null)
    val lensPrompt: StateFlow<String?> = _lensPrompt

    private val events = Channel<IdentifyEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    /**
     * D90. The lookup runs when asked — the Search online button, the keyboard's search key, or
     * a name arriving from Lens — never per keystroke. A newer ask cancels an older lookup.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val online: Flow<OnlineLookup> =
        asked.transformLatest { ask ->
            val name = ask?.first ?: return@transformLatest emit(OnlineLookup.Idle)
            emit(OnlineLookup.Searching(name))
            emit(if (network.online.value) OnlineLookup.Done(name, lookups.lookup(name)) else OnlineLookup.Offline(name))
        }

    val uiState: StateFlow<IdentifyUiState> = identifyUiState(
        photo = photo,
        species = repository.speciesSummaries(),
        query = query,
        selectedId = selectedId,
        capturing = workflow.busy,
        online = online,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IdentifyUiState(photo))

    private val prepareLensPrompt = viewModelScope.launch {
        val facts = withContext(Dispatchers.IO) { photos.readExif(photo.uri) }
        located.value = Coordinates.from(facts.lat, facts.lng) != null
        val lat = facts.lat ?: return@launch
        val lng = facts.lng ?: return@launch
        _lensPrompt.value = lensPromptFor(
            withContext(Dispatchers.IO) { withTimeoutOrNull(PLACE_NAME_TIMEOUT_MS) { placeNamer.nameFor(lat, lng) } },
        )
    }

    /** Bound the time before Lens opens, including EXIF reads from cloud-backed photos. */
    suspend fun awaitLensPrompt() {
        withTimeoutOrNull(PLACE_NAME_TIMEOUT_MS) { prepareLensPrompt.join() }
    }

    fun onQueryChange(value: String) {
        lens.skipAutoOpen()
        query.value = value
    }

    /** D90. */
    fun onSearchOnline() {
        uiState.value.onlineName?.let(::ask)
    }

    private fun ask(name: String) {
        asked.value = name to (asked.value?.second ?: 0) + 1
    }

    fun onSelect(speciesId: String) {
        selectedId.value = if (selectedId.value == speciesId) null else speciesId
    }

    fun onLensName(name: String) {
        query.value = name
        // D90: a name from Lens is one paste, not typing, so it is looked up without a tap.
        viewModelScope.launch {
            onlineLookupName(repository.speciesSummaries().first(), name, selectedId.value)?.let(::ask)
        }
    }

    /** D81: capture the species the dex holds, or — when it holds none by that name — add it. */
    fun onRegister(metadata: SightingMetadata) {
        val state = uiState.value
        if (!state.canRegister) return
        val species = state.target
        val hasGps: suspend () -> Boolean = { located.first { it != null } == true }
        if (species != null) {
            workflow.register(
                photo, species.id, metadata, hasGps,
                onSaved = { events.send(IdentifyEvent.Captured(it.speciesId, it.isFirst, it.personalBest)) },
                onUnreadable = { events.send(IdentifyEvent.Unreadable) },
            )
        } else {
            val name = state.addableName ?: return
            workflow.withPlace(photo, hasGps) { place ->
                events.send(IdentifyEvent.Add(name, photo, place, state.prefetched))
                true
            }
        }
    }

    fun onLeave() {
        viewModelScope.launch { registrar.releaseUnusedGrant(photo.uri) }
    }

    companion object {
        private const val PLACE_NAME_TIMEOUT_MS = 3_000L

        fun factory(container: AppContainer, photo: PickedPhoto): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    IdentifyViewModel(
                        repository = container.dexRepository,
                        registrar = container.captureRegistrar,
                        photos = container.photoGateway,
                        photo = photo,
                        gazetteer = container.placeGazetteer,
                        lookups = container.speciesLookupRepository,
                        network = container.networkMonitor,
                        placeNamer = container.placeNamer,
                        savedState = createSavedStateHandle(),
                        autoOpenLens = container.settings.autoOpenLensNow(),
                    )
                }
            }
    }
}
