package warikan.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import warikan.app.data.EventRepository
import warikan.domain.CompletedTransferId
import warikan.domain.Event
import warikan.domain.EventError
import warikan.domain.EventResult
import warikan.domain.ParticipantId
import warikan.domain.Transfer

/** イベント詳細画面からの一度きりの知らせ。 */
sealed interface EventDetailEffect {
    /** 最後の未済を済にしたので、イベント [eventId] が自動でアーカイブされた。 */
    data class AutoArchived(val eventId: Long) : EventDetailEffect

    /** イベントを削除した。 */
    data object Deleted : EventDetailEffect
}

/** イベント詳細画面（S3〜S5、S8）の状態と操作。 */
class EventDetailViewModel(
    private val eventId: Long,
    private val repository: EventRepository,
) : ViewModel() {
    /** 表示中のイベント。読み込み中は null。 */
    val event: StateFlow<Event?> =
        repository.observe(eventId).stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    private val _error = MutableStateFlow<EventError?>(null)

    /** 直前の操作が拒否された理由。表示したら [dismissError] で消す。 */
    val error: StateFlow<EventError?> = _error.asStateFlow()

    private val effectChannel = Channel<EventDetailEffect>(Channel.BUFFERED)

    /** 画面遷移などの一度きりの知らせ。 */
    val effects: Flow<EventDetailEffect> = effectChannel.receiveAsFlow()

    fun rename(name: String) = perform { it.rename(name) }

    fun addParticipant(name: String, joinSplitAll: Boolean) = perform { it.addParticipant(name, joinSplitAll) }

    fun renameParticipant(id: ParticipantId, name: String) = perform { it.renameParticipant(id, name) }

    fun removeParticipant(id: ParticipantId) = perform { it.removeParticipant(id) }

    fun markCompleted(transfer: Transfer) = perform(
        onUpdated = { if (it.isAutoArchived) effectChannel.send(EventDetailEffect.AutoArchived(eventId)) },
    ) { it.markCompleted(transfer) }

    fun unmarkCompleted(id: CompletedTransferId) = perform { it.unmarkCompleted(id) }

    fun archive() = perform { it.archive() }

    fun restore() = perform { it.restore() }

    fun delete() {
        viewModelScope.launch {
            repository.delete(eventId)
            effectChannel.send(EventDetailEffect.Deleted)
        }
    }

    fun dismissError() {
        _error.value = null
    }

    private fun perform(onUpdated: suspend (Event) -> Unit = {}, operation: (Event) -> EventResult) {
        viewModelScope.launch {
            when (val result = repository.update(eventId, operation)) {
                is EventResult.Updated -> onUpdated(result.event)
                is EventResult.Rejected -> _error.value = result.error
            }
        }
    }
}
