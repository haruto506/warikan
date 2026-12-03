package warikan.app.ui.advance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import warikan.app.data.EventRepository
import warikan.domain.AdvanceEntry
import warikan.domain.AdvanceId
import warikan.domain.AdvanceInput
import warikan.domain.Event
import warikan.domain.EventError
import warikan.domain.EventResult
import java.time.LocalDate

/**
 * 立替の入力・編集画面（S6）の状態と操作。
 * [advanceId] が null なら新しい立替の追加、そうでなければその立替の編集。
 */
class AdvanceEditViewModel(
    private val eventId: Long,
    private val advanceId: AdvanceId?,
    private val repository: EventRepository,
    /** 新しい立替の日付の初期値。 */
    val today: LocalDate,
) : ViewModel() {
    /** 立替を記録するイベント。読み込み中は null。 */
    val event: StateFlow<Event?> =
        repository.observe(eventId).stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    private val _error = MutableStateFlow<EventError?>(null)

    /** 保存が拒否された理由。 */
    val error: StateFlow<EventError?> = _error.asStateFlow()

    private val _closed = MutableStateFlow(false)

    /** 保存または削除が終わり、画面を閉じてよいか。 */
    val closed: StateFlow<Boolean> = _closed.asStateFlow()

    /** 編集中の立替。新しい立替の追加なら null。 */
    fun entryOf(event: Event): AdvanceEntry? = advanceId?.let { id -> event.advances.firstOrNull { it.id == id } }

    fun save(input: AdvanceInput) = perform { event ->
        if (advanceId == null) event.addAdvance(input) else event.editAdvance(advanceId, input)
    }

    fun delete() = perform { event -> event.removeAdvance(requireNotNull(advanceId)) }

    fun dismissError() {
        _error.value = null
    }

    private fun perform(operation: (Event) -> EventResult) {
        viewModelScope.launch {
            when (val result = repository.update(eventId, operation)) {
                is EventResult.Updated -> _closed.value = true
                is EventResult.Rejected -> _error.value = result.error
            }
        }
    }
}
