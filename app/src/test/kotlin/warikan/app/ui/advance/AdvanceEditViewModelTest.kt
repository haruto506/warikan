package warikan.app.ui.advance

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import warikan.app.data.EventRepository
import warikan.app.ui.inMemoryDatabase
import warikan.domain.AdvanceError
import warikan.domain.AdvanceInput
import warikan.domain.Bearers
import warikan.domain.Event
import warikan.domain.EventError
import warikan.domain.EventResult
import warikan.domain.Transfer
import java.time.LocalDate
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AdvanceEditViewModelTest {
    private val db = inMemoryDatabase()
    private val repository = EventRepository(db, clock = { 0L })
    private val today = LocalDate.of(2026, 12, 2)

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
    }

    @Test
    fun `新しい立替を保存すると、イベントに追加されて画面を閉じる知らせが出る`() = runTest {
        val id = repository.create((Event.create("旅行", listOf("A", "B")) as EventResult.Updated).event)
        val viewModel = AdvanceEditViewModel(id, advanceId = null, repository, today)
        val event = viewModel.event.filterNotNull().first()
        val (a, b) = event.participants.map { it.id }

        viewModel.save(AdvanceInput(2_000, a, Bearers.All, today, title = "夕食", receipt = null))

        viewModel.closed.first { it }
        assertEquals(listOf(Transfer(from = b, to = a, amount = 1_000)), repository.load(id)?.pendingTransfers)
    }

    @Test
    fun `金額が不正なら保存されず、誤りが画面の状態に出る`() = runTest {
        val id = repository.create((Event.create("旅行", listOf("A", "B")) as EventResult.Updated).event)
        val viewModel = AdvanceEditViewModel(id, advanceId = null, repository, today)
        val a = viewModel.event.filterNotNull().first().participants.first().id

        viewModel.save(AdvanceInput(0, a, Bearers.All, today, title = "", receipt = null))

        assertEquals(
            EventError.InvalidAdvance(setOf(AdvanceError.AMOUNT_TOO_SMALL)),
            viewModel.error.filterNotNull().first(),
        )
    }
}
