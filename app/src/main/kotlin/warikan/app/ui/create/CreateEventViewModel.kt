package warikan.app.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import warikan.app.data.EventRepository
import warikan.domain.Event
import warikan.domain.EventError
import warikan.domain.EventResult

/** イベント作成画面（S2）の状態と操作。 */
class CreateEventViewModel(private val repository: EventRepository) : ViewModel() {
    private val _suggestions = MutableStateFlow<List<String>>(emptyList())

    /** 参加者名の候補（過去に入力した名前）。 */
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _error = MutableStateFlow<EventError?>(null)

    /** 作成が拒否された理由。 */
    val error: StateFlow<EventError?> = _error.asStateFlow()

    private val _created = MutableStateFlow<Long?>(null)

    /** 作成したイベントの ID。作成前は null。 */
    val created: StateFlow<Long?> = _created.asStateFlow()

    init {
        viewModelScope.launch { _suggestions.value = repository.pastParticipantNames() }
    }

    fun create(name: String, participantNames: List<String>) {
        viewModelScope.launch {
            when (val result = Event.create(name, participantNames)) {
                is EventResult.Updated -> _created.value = repository.create(result.event)
                is EventResult.Rejected -> _error.value = result.error
            }
        }
    }

    fun dismissError() {
        _error.value = null
    }
}
