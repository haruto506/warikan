package warikan.app.ui.detail

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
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
import warikan.domain.EventError
import warikan.domain.EventResult
import java.time.LocalDate
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EventDetailViewModelTest {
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
    fun `最後の未済の送金を済にすると、保存されて自動アーカイブの通知が出る`() = runTest {
        val id = repository.create(eventWithOnePendingTransfer())
        val viewModel = EventDetailViewModel(id, repository)
        val event = viewModel.event.filterNotNull().first()

        viewModel.markCompleted(event.pendingTransfers.single())

        assertEquals(EventDetailEffect.AutoArchived(id), viewModel.effects.first())
        assertEquals(true, repository.load(id)?.isArchived)
    }

    @Test
    fun `拒否された操作の誤りが画面の状態に出る`() = runTest {
        val id = repository.create(eventWithOnePendingTransfer())
        val viewModel = EventDetailViewModel(id, repository)
        val event = viewModel.event.filterNotNull().first()

        viewModel.removeParticipant(event.participants.first().id)

        val error = viewModel.error.filterNotNull().first()
        assertEquals(EventError.ParticipantInUse(event.advances.map { it.id }), error)
    }

    /** A が 2,000 円を A・B で割る立替があり、B→A の送金だけが未済のイベント。 */
    private fun eventWithOnePendingTransfer(): Event {
        val event = (Event.create("旅行", listOf("A", "B")) as EventResult.Updated).event
        val a = event.participants.first().id
        val input = AdvanceInput(2_000, a, Bearers.All, LocalDate.of(2026, 12, 1), title = "", receipt = null)
        return (event.addAdvance(input) as EventResult.Updated).event
    }
}
