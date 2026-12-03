package warikan.app.ui.list

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import warikan.app.data.AppDatabase
import warikan.app.data.EventRepository
import warikan.domain.AdvanceInput
import warikan.domain.Bearers
import warikan.domain.Event
import warikan.domain.EventResult
import java.time.LocalDate
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EventListViewModelTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val repository = EventRepository(db, clock = { 0L })

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
    }

    @Test
    fun `自動アーカイブを元に戻すと、通常の一覧に戻り未済の送金も戻る`() = runTest {
        val id = repository.create(autoArchivedEvent())
        val viewModel = EventListViewModel(repository)

        viewModel.undoAutoArchive(id)

        val summary = viewModel.events.first { list -> list.any { it.id == id } }.single()
        assertEquals(1, summary.pendingCount)
    }

    /** A が 2,000 円を A・B で割り、B→A の送金を済にして自動でアーカイブされたイベント。 */
    private fun autoArchivedEvent(): Event {
        val event = (Event.create("旅行", listOf("A", "B")) as EventResult.Updated).event
        val a = event.participants.first().id
        val input = AdvanceInput(2_000, a, Bearers.All, LocalDate.of(2026, 12, 1), title = "", receipt = null)
        val withAdvance = (event.addAdvance(input) as EventResult.Updated).event
        return (withAdvance.markCompleted(withAdvance.pendingTransfers.single()) as EventResult.Updated).event
    }
}
