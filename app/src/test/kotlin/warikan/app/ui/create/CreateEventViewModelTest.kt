package warikan.app.ui.create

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
import warikan.app.data.EventRepository
import warikan.app.ui.inMemoryDatabase
import warikan.domain.EventError
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CreateEventViewModelTest {
    private val db = inMemoryDatabase()
    private val repository = EventRepository(db, clock = { 0L })

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
    }

    @Test
    fun `イベントを作ると保存され、作ったイベントのIDが知らされる`() = runTest {
        val viewModel = CreateEventViewModel(repository)

        viewModel.create(name = "沖縄旅行", participantNames = listOf("A", "B"))

        val id = viewModel.created.filterNotNull().first()
        assertEquals("沖縄旅行", repository.load(id)?.name)
    }

    @Test
    fun `名前が不正なら保存されず、誤りが画面の状態に出る`() = runTest {
        val viewModel = CreateEventViewModel(repository)

        viewModel.create(name = " ", participantNames = listOf("A"))

        assertEquals(EventError.InvalidEventName, viewModel.error.filterNotNull().first())
    }
}
