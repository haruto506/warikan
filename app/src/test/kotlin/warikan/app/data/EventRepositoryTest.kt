package warikan.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import warikan.domain.AdvanceInput
import warikan.domain.Bearers
import warikan.domain.Event
import warikan.domain.EventResult
import java.time.LocalDate
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class EventRepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private var now = 1_000L
    private val repository = EventRepository(db, clock = { now })

    @After
    fun close() = db.close()

    @Test
    fun `保存したイベントを読み戻すと、立替や済の送金も含めて同じ内容になる`() = runTest {
        val event = sampleEvent()

        val id = repository.create(event)

        assertEquals(event, repository.load(id))
    }

    @Test
    fun `イベント一覧は作成日の新しい順に並び、参加者数・立替件数・合計・未済件数を持つ`() = runTest {
        now = 1_000L
        val older = repository.create(sampleEvent())
        now = 2_000L
        val newer = repository.create(Event.create("BBQ", listOf("X", "Y")).let { (it as EventResult.Updated).event })

        val summaries = repository.observeSummaries(archived = false).first()

        assertEquals(
            listOf(
                EventSummary(id = newer, name = "BBQ", participantCount = 2, advanceCount = 0, total = 0, pendingCount = 0),
                EventSummary(id = older, name = "沖縄旅行", participantCount = 3, advanceCount = 2, total = 10_000, pendingCount = 2),
            ),
            summaries,
        )
    }

    @Test
    fun `操作した結果が保存され、アーカイブ一覧はアーカイブした日の新しい順に並ぶ`() = runTest {
        now = 1_000L
        val first = repository.create(sampleEvent())
        now = 2_000L
        val second = repository.create(sampleEvent())

        now = 3_000L
        repository.update(second) { it.archive() }
        now = 4_000L
        repository.update(first) { it.archive() }

        assertEquals(listOf(first, second), repository.observeSummaries(archived = true).first().map { it.id })
        assertEquals(emptyList(), repository.observeSummaries(archived = false).first())
    }

    @Test
    fun `過去の参加者名は重複なしで、最近のイベントで使った名前から並ぶ`() = runTest {
        now = 1_000L
        repository.create((Event.create("旅行", listOf("A", "B")) as EventResult.Updated).event)
        now = 2_000L
        repository.create((Event.create("飲み会", listOf("B", "C")) as EventResult.Updated).event)

        assertEquals(listOf("B", "C", "A"), repository.pastParticipantNames())
    }

    /** A・B・C の3人で、全員で割る立替とBとCで割る立替があり、送金を1件済にしたイベント。 */
    private fun sampleEvent(): Event {
        var event = (Event.create("沖縄旅行", listOf("A", "B", "C")) as EventResult.Updated).event
        val (a, b, c) = event.participants.map { it.id }
        event = event.apply { it.addAdvance(input(9_000, a, Bearers.All, receipt = "receipts/1.jpg")) }
        event = event.apply { it.addAdvance(input(1_000, b, Bearers.Only(setOf(b, c)))) }
        event = event.apply { it.markCompleted(it.pendingTransfers.first()) }
        return event
    }

    private fun Event.apply(operation: (Event) -> EventResult): Event = (operation(this) as EventResult.Updated).event

    private fun input(amount: Int, payer: warikan.domain.ParticipantId, bearers: Bearers, receipt: String? = null) =
        AdvanceInput(amount, payer, bearers, LocalDate.of(2026, 12, 1), title = "夕食", receipt = receipt)
}
