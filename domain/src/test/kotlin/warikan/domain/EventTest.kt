package warikan.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class EventTest {
    @Test
    fun `イベントを作ると、参加者が登録され、未済の送金はない`() {
        val event = updated(Event.create(name = "沖縄旅行", participantNames = listOf("A", "B", "C")))

        assertEquals("沖縄旅行", event.name)
        assertEquals(listOf("A", "B", "C"), event.participants.map { it.name })
        assertEquals(emptyList(), event.pendingTransfers)
    }

    @Test
    fun `前後の空白を除いて同じ名前の参加者がいるイベントは作れない`() {
        val result = Event.create(name = "沖縄旅行", participantNames = listOf("田中", " 田中 "))

        assertEquals(EventResult.Rejected(EventError.DuplicateParticipantName("田中")), result)
    }

    @Test
    fun `参加者名は空欄にできず、20文字まで`() {
        val twenty = "あ".repeat(20)

        assertIs<EventResult.Updated>(Event.create(name = "旅行", participantNames = listOf(twenty)))
        assertEquals(
            EventResult.Rejected(EventError.InvalidParticipantName),
            Event.create(name = "旅行", participantNames = listOf(twenty + "あ")),
        )
        assertEquals(
            EventResult.Rejected(EventError.InvalidParticipantName),
            Event.create(name = "旅行", participantNames = listOf("  ")),
        )
    }

    @Test
    fun `イベント名は空欄にできず、30文字まで`() {
        val thirty = "あ".repeat(30)

        assertIs<EventResult.Updated>(Event.create(name = thirty, participantNames = listOf("A")))
        assertEquals(
            EventResult.Rejected(EventError.InvalidEventName),
            Event.create(name = thirty + "あ", participantNames = listOf("A")),
        )
        assertEquals(
            EventResult.Rejected(EventError.InvalidEventName),
            Event.create(name = " ", participantNames = listOf("A")),
        )
    }

    @Test
    fun `参加者が1人もいないイベントは作れない`() {
        val result = Event.create(name = "旅行", participantNames = emptyList())

        assertEquals(EventResult.Rejected(EventError.NoParticipants), result)
    }

    @Test
    fun `全員で割る立替を追加すると、未済の送金に反映される`() {
        val event = eventWith("A", "B")
        val (a, b) = event.participants.map { it.id }

        val updated = updated(event.addAdvance(input(amount = 2_000, payer = a, bearers = Bearers.All)))

        assertEquals(listOf(Transfer(from = b, to = a, amount = 1_000)), updated.pendingTransfers)
    }

    @Test
    fun `参加者でない人を支払者や負担者にした立替は追加できない`() {
        val event = eventWith("A", "B")
        val (a, b) = event.participants.map { it.id }
        val stranger = ParticipantId("stranger")

        val byStranger = event.addAdvance(input(amount = 1_000, payer = stranger, bearers = Bearers.All))
        val forStranger = event.addAdvance(input(amount = 1_000, payer = a, bearers = Bearers.Only(setOf(b, stranger))))

        assertEquals(EventResult.Rejected(EventError.UnknownParticipant), byStranger)
        assertEquals(EventResult.Rejected(EventError.UnknownParticipant), forStranger)
    }

    @Test
    fun `送金を済にすると、未済から済の一覧へ移る`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All)))

        val updated = updated(withAdvance.markCompleted(Transfer(from = b, to = a, amount = 1_000)))

        assertEquals(listOf(Transfer(from = c, to = a, amount = 1_000)), updated.pendingTransfers)
        assertEquals(listOf(Transfer(from = b, to = a, amount = 1_000)), updated.completedTransfers.map { it.transfer })
    }

    @Test
    fun `未済の一覧にない送金は済にできない`() {
        val event = eventWith("A", "B")
        val (a, b) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 2_000, payer = a, bearers = Bearers.All)))

        val result = withAdvance.markCompleted(Transfer(from = b, to = a, amount = 999))

        assertEquals(EventResult.Rejected(EventError.NotPendingTransfer), result)
    }

    @Test
    fun `最後の未済の送金を済にすると、自動でアーカイブされる`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All)))

        val oneLeft = updated(withAdvance.markCompleted(Transfer(from = b, to = a, amount = 1_000)))
        val allDone = updated(oneLeft.markCompleted(Transfer(from = c, to = a, amount = 1_000)))

        assertEquals(false, oneLeft.isArchived)
        assertEquals(true, allDone.isArchived)
    }

    @Test
    fun `アーカイブしたイベントには立替を追加できない`() {
        val (archived, a) = archivedEvent()

        val result = archived.addAdvance(input(amount = 500, payer = a, bearers = Bearers.All))

        assertEquals(EventResult.Rejected(EventError.Archived), result)
    }

    @Test
    fun `アーカイブから戻すと、また立替を追加できる`() {
        val (archived, a) = archivedEvent()

        val restored = updated(archived.restore())
        val result = restored.addAdvance(input(amount = 500, payer = a, bearers = Bearers.All))

        assertEquals(false, restored.isArchived)
        assertIs<EventResult.Updated>(result)
    }

    @Test
    fun `済を外すと、その送金は未済に戻る`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All)))
        val marked = updated(withAdvance.markCompleted(Transfer(from = b, to = a, amount = 1_000)))

        val unmarked = updated(marked.unmarkCompleted(marked.completedTransfers.single().id))

        assertEquals(
            setOf(Transfer(from = b, to = a, amount = 1_000), Transfer(from = c, to = a, amount = 1_000)),
            unmarked.pendingTransfers.toSet(),
        )
        assertEquals(emptyList(), unmarked.completedTransfers)
    }

    @Test
    fun `未済の送金が残っていても手動でアーカイブでき、未済の送金はそのまま残る`() {
        val event = eventWith("A", "B")
        val (a, b) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 2_000, payer = a, bearers = Bearers.All)))

        val archived = updated(withAdvance.archive())

        assertEquals(true, archived.isArchived)
        assertEquals(listOf(Transfer(from = b, to = a, amount = 1_000)), archived.pendingTransfers)
    }

    @Test
    fun `参加者を追加して全員で割る立替にも加えると、その立替を割り直す`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All)))

        val updated = updated(withAdvance.addParticipant(name = "D", joinSplitAll = true))
        val d = updated.participants.single { it.name == "D" }.id

        assertEquals(
            setOf(
                Transfer(from = b, to = a, amount = 750),
                Transfer(from = c, to = a, amount = 750),
                Transfer(from = d, to = a, amount = 750),
            ),
            updated.pendingTransfers.toSet(),
        )
    }

    @Test
    fun `追加した参加者を全員で割る立替に加えないと、その立替は一部の人だけで割る立替に変わる`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All)))

        val withD = updated(withAdvance.addParticipant(name = "D", joinSplitAll = false))
        val withE = updated(withD.addParticipant(name = "E", joinSplitAll = true))

        assertEquals(false, withD.advances.single().splitAll)
        assertEquals(
            setOf(Transfer(from = b, to = a, amount = 1_000), Transfer(from = c, to = a, amount = 1_000)),
            withE.pendingTransfers.toSet(),
        )
    }

    @Test
    fun `追加する参加者の名前にも、空欄不可と重複不可のルールが適用される`() {
        val event = eventWith("A", "B")

        assertEquals(
            EventResult.Rejected(EventError.DuplicateParticipantName("A")),
            event.addParticipant(name = " A ", joinSplitAll = true),
        )
        assertEquals(
            EventResult.Rejected(EventError.InvalidParticipantName),
            event.addParticipant(name = "", joinSplitAll = true),
        )
    }

    @Test
    fun `参加者の名前を変更でき、他の参加者と同じ名前にはできない`() {
        val event = eventWith("A", "B")
        val (_, b) = event.participants.map { it.id }

        val renamed = updated(event.renameParticipant(b, name = "Bob"))

        assertEquals(listOf("A", "Bob"), renamed.participants.map { it.name })
        assertEquals(
            EventResult.Rejected(EventError.DuplicateParticipantName("A")),
            event.renameParticipant(b, name = "A"),
        )
    }

    @Test
    fun `立替に関わっている参加者は削除できず、関わっている立替が返される`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val first = updated(event.addAdvance(input(amount = 2_000, payer = a, bearers = Bearers.Only(setOf(a, b)))))
        val second = updated(first.addAdvance(input(amount = 900, payer = c, bearers = Bearers.All)))

        val result = second.removeParticipant(b)

        assertEquals(EventResult.Rejected(EventError.ParticipantInUse(second.advances.map { it.id })), result)
    }

    @Test
    fun `どの立替にも関わっていない参加者は削除できる`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 2_000, payer = a, bearers = Bearers.Only(setOf(a, b)))))

        val updated = updated(withAdvance.removeParticipant(c))

        assertEquals(listOf("A", "B"), updated.participants.map { it.name })
    }

    @Test
    fun `最後の1人の参加者は削除できない`() {
        val event = eventWith("A")

        val result = event.removeParticipant(event.participants.single().id)

        assertEquals(EventResult.Rejected(EventError.LastParticipant), result)
    }

    @Test
    fun `済の送金がある立替を削除すると、払い戻しの送金が出る`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All)))
        val marked = updated(withAdvance.markCompleted(Transfer(from = b, to = a, amount = 1_000)))

        val updated = updated(marked.removeAdvance(marked.advances.single().id))

        assertEquals(listOf(Transfer(from = a, to = b, amount = 1_000)), updated.pendingTransfers)
    }

    @Test
    fun `済の送金に含まれる参加者は、立替に関わっていなくても削除できない`() {
        val event = eventWith("A", "B", "C")
        val (a, b) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All)))
        val marked = updated(withAdvance.markCompleted(Transfer(from = b, to = a, amount = 1_000)))
        val noAdvances = updated(marked.removeAdvance(marked.advances.single().id))

        val result = noAdvances.removeParticipant(b)

        assertEquals(EventResult.Rejected(EventError.ParticipantHasCompletedTransfers), result)
    }

    @Test
    fun `立替を編集すると、同じ立替のまま未済の送金が計算し直される`() {
        val event = eventWith("A", "B")
        val (a, b) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 2_000, payer = a, bearers = Bearers.All)))
        val id = withAdvance.advances.single().id

        val edited = updated(withAdvance.editAdvance(id, input(amount = 4_000, payer = a, bearers = Bearers.All)))

        assertEquals(listOf(id), edited.advances.map { it.id })
        assertEquals(listOf(Transfer(from = b, to = a, amount = 2_000)), edited.pendingTransfers)
    }

    @Test
    fun `アーカイブしたイベントは、立替・参加者・送金のどの操作でも変更できない`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.All)))
        val marked = updated(withAdvance.markCompleted(Transfer(from = b, to = a, amount = 1_000)))
        val archived = updated(marked.archive()) // C→A 1,000 円が未済のまま
        val advanceId = archived.advances.first().id

        val attempts = mapOf(
            "editAdvance" to archived.editAdvance(advanceId, input(amount = 100, payer = a, bearers = Bearers.All)),
            "removeAdvance" to archived.removeAdvance(advanceId),
            "addParticipant" to archived.addParticipant(name = "D", joinSplitAll = false),
            "renameParticipant" to archived.renameParticipant(c, name = "Carol"),
            "removeParticipant" to archived.removeParticipant(c),
            "markCompleted" to archived.markCompleted(archived.pendingTransfers.single()),
            "unmarkCompleted" to archived.unmarkCompleted(archived.completedTransfers.single().id),
            "rename" to archived.rename(name = "沖縄旅行"),
        )

        assertEquals(attempts.mapValues { EventResult.Rejected(EventError.Archived) }, attempts)
    }

    @Test
    fun `参加者ごとの支払額と負担額は、立替に関わっていない参加者も0円として含む`() {
        val event = eventWith("A", "B", "C")
        val (a, b, c) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 1_000, payer = a, bearers = Bearers.Only(setOf(a, b)))))

        assertEquals(
            mapOf(
                a to Totals(paid = 1_000, burden = 500),
                b to Totals(paid = 0, burden = 500),
                c to Totals(paid = 0, burden = 0),
            ),
            withAdvance.totals,
        )
    }

    @Test
    fun `負担者として全員を個別に選んだ立替も、全員で割る立替として扱う`() {
        val event = eventWith("A", "B")
        val (a, b) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 3_000, payer = a, bearers = Bearers.Only(setOf(a, b)))))

        val withC = updated(withAdvance.addParticipant(name = "C", joinSplitAll = true))
        val c = withC.participants.single { it.name == "C" }.id

        assertEquals(
            setOf(Transfer(from = b, to = a, amount = 1_000), Transfer(from = c, to = a, amount = 1_000)),
            withC.pendingTransfers.toSet(),
        )
    }

    @Test
    fun `存在しない立替や済の送金を指定した操作は拒否される`() {
        val event = eventWith("A", "B")

        assertEquals(EventResult.Rejected(EventError.UnknownAdvance), event.removeAdvance(AdvanceId("none")))
        assertEquals(
            EventResult.Rejected(EventError.UnknownCompletedTransfer),
            event.unmarkCompleted(CompletedTransferId("none")),
        )
    }

    @Test
    fun `名前の文字数は、組み合わせの絵文字も見た目の1文字として数える`() {
        val family = "👨‍👩‍👧" // 👨‍👩‍👧（5つの文字の組み合わせ）

        assertIs<EventResult.Updated>(Event.create(name = family.repeat(30), participantNames = listOf(family.repeat(20))))
        assertEquals(
            EventResult.Rejected(EventError.InvalidParticipantName),
            Event.create(name = "旅行", participantNames = listOf(family.repeat(21))),
        )
    }

    @Test
    fun `自動アーカイブを取り消すと、最後に付けた済が外れて通常の状態に戻る`() {
        val (archived, a) = archivedEvent()
        val b = archived.participants.single { it.name == "B" }.id

        val undone = updated(archived.undoAutoArchive())

        assertEquals(true, archived.isAutoArchived)
        assertEquals(false, undone.isArchived)
        assertEquals(emptyList(), undone.completedTransfers)
        assertEquals(listOf(Transfer(from = b, to = a, amount = 1_000)), undone.pendingTransfers)
    }

    @Test
    fun `手動でアーカイブしたイベントは、自動アーカイブの取り消しができない`() {
        val event = eventWith("A", "B")
        val archived = updated(event.archive())

        assertEquals(false, archived.isAutoArchived)
        assertEquals(EventResult.Rejected(EventError.NotAutoArchived), archived.undoAutoArchive())
    }

    @Test
    fun `イベント名を変更でき、作成時と同じルールが適用される`() {
        val event = eventWith("A")

        assertEquals("沖縄旅行", updated(event.rename(name = " 沖縄旅行 ")).name)
        assertEquals(EventResult.Rejected(EventError.InvalidEventName), event.rename(name = ""))
    }

    /** A が 2,000 円を A・B で割る立替を入れ、B→A の送金を済にしてアーカイブしたイベント。 */
    private fun archivedEvent(): Pair<Event, ParticipantId> {
        val event = eventWith("A", "B")
        val (a, b) = event.participants.map { it.id }
        val withAdvance = updated(event.addAdvance(input(amount = 2_000, payer = a, bearers = Bearers.All)))
        val archived = updated(withAdvance.markCompleted(Transfer(from = b, to = a, amount = 1_000)))
        check(archived.isArchived)
        return archived to a
    }

    private fun input(amount: Int, payer: ParticipantId, bearers: Bearers) = AdvanceInput(
        amount = amount,
        payer = payer,
        bearers = bearers,
        date = LocalDate.of(2026, 12, 1),
        title = "",
        receipt = null,
    )
}
