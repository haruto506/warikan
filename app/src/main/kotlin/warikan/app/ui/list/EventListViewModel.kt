package warikan.app.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import warikan.app.data.EventRepository
import warikan.app.data.EventSummary

/** イベント一覧（S1）と、アーカイブ一覧（S7、[archived] が true のとき）の状態と操作。 */
class EventListViewModel(
    private val repository: EventRepository,
    archived: Boolean = false,
) : ViewModel() {
    /** 表示するイベントの一覧。 */
    val events: StateFlow<List<EventSummary>> =
        repository.observeSummaries(archived).stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = emptyList())

    /** 自動アーカイブを取り消す（スナックバーの「元に戻す」）。 */
    fun undoAutoArchive(eventId: Long) {
        viewModelScope.launch { repository.update(eventId) { it.undoAutoArchive() } }
    }
}
