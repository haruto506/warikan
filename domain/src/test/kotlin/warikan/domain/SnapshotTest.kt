package warikan.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class SnapshotTest {
    @Test
    fun `書き出した状態から復元すると元と同じイベントになり、IDの連番も続きから振られる`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvances = updated(
            event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All, receipt = "receipts/1.jpg")),
        ).let { updated(it.addAdvance(input(amount = 1_000, payer = b, bearers = Bearers.Only(setOf(b, c))))) }
        val marked = updated(withAdvances.markCompleted(withAdvances.pendingTransfers.first()))

        val restored = Event.fromSnapshot(marked.snapshot())
        val original = updated(marked.addParticipant(name = "D", joinSplitAll = false))
        val continued = updated(restored.addParticipant(name = "D", joinSplitAll = false))

        assertEquals(marked, restored)
        assertEquals(original.participants.last().id, continued.participants.last().id)
    }

    private fun input(amount: Int, payer: ParticipantId, bearers: Bearers, receipt: String? = null) = AdvanceInput(
        amount = amount,
        payer = payer,
        bearers = bearers,
        date = LocalDate.of(2026, 12, 1),
        title = "夕食",
        receipt = receipt,
    )
}
