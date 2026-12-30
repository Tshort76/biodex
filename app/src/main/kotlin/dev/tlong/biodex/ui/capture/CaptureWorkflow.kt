package dev.tlong.biodex.ui.capture

import dev.tlong.biodex.data.photo.CaptureRegistrar
import dev.tlong.biodex.data.photo.CaptureRegistrar.RegisterResult
import dev.tlong.biodex.data.place.PlaceGazetteer
import dev.tlong.biodex.domain.PlaceAnswer
import dev.tlong.biodex.domain.SightingMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One in-flight photo per screen. Only an open place prompt needs the gazetteer or recent places. */
class CaptureWorkflow(
    private val scope: CoroutineScope,
    private val registrar: CaptureRegistrar,
    gazetteer: PlaceGazetteer,
    recent: Flow<List<String>>,
) {
    private sealed interface Step {
        data object Idle : Step
        data object Working : Step
        class NeedsPlace(val photo: PickedPhoto, val action: suspend (PlaceAnswer?) -> Boolean) : Step
    }

    private val step = MutableStateFlow<Step>(Step.Idle)
    private val query = MutableStateFlow("")
    val busy = step.map { it != Step.Idle }

    @OptIn(ExperimentalCoroutinesApi::class)
    val prompt = step.flatMapLatest { current ->
        if (current !is Step.NeedsPlace) return@flatMapLatest flowOf(null)
        placeSearchState(
            query = query,
            gazetteer = flow { emit(gazetteer.places()) }.onStart { emit(emptyList()) },
            recent = recent,
        ).flowOn(Dispatchers.Default)
    }.stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

    fun register(
        photo: PickedPhoto,
        speciesId: String,
        metadata: SightingMetadata,
        located: suspend () -> Boolean,
        onSaved: suspend (RegisterResult.Registered) -> Unit,
        onUnreadable: suspend () -> Unit,
    ) {
        if (metadata.rating == null) return
        withPlace(photo, located) { place ->
            when (val result = registrar.register(speciesId, photo.uri, place = place, metadata = metadata)) {
                is RegisterResult.Registered -> onSaved(result)
                is RegisterResult.ThumbnailFailed -> onUnreadable()
                RegisterResult.PlaceMissing -> return@withPlace false
            }
            true
        }
    }

    /** A new name uses the same prompt before handing the photo to the confirmation card. */
    fun withPlace(
        photo: PickedPhoto,
        located: suspend () -> Boolean,
        action: suspend (PlaceAnswer?) -> Boolean,
    ) {
        if (!step.compareAndSet(Step.Idle, Step.Working)) return
        val pending = Step.NeedsPlace(photo, action)
        scope.launch {
            if (located()) resume(pending, null) else step.value = pending
        }
    }

    private suspend fun resume(pending: Step.NeedsPlace, answer: PlaceAnswer?) {
        step.value = if (pending.action(answer)) Step.Idle else pending
    }

    fun search(value: String) {
        query.value = value
    }

    fun submit(typed: String) {
        val pending = step.value as? Step.NeedsPlace ?: return
        val answer = placeAnswerFor(typed, prompt.value ?: return) ?: return
        step.value = Step.Working
        query.value = ""
        scope.launch { resume(pending, answer) }
    }

    fun cancel(releasePhoto: Boolean) {
        val pending = step.value as? Step.NeedsPlace ?: return
        step.value = Step.Idle
        query.value = ""
        if (releasePhoto) scope.launch { registrar.releaseUnusedGrant(pending.photo.uri) }
    }
}
