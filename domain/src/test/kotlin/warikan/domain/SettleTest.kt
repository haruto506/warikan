package warikan.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class SettleTest {
    private val a = ParticipantId("A")
    private val b = ParticipantId("B")
    private val c = ParticipantId("C")

    @Test
    fun `立替1件を2人で割ると、負担者が支払者に半額を送金する`() {
        val advances = listOf(advance(amount = 2_000, payer = a, bearers = setOf(a, b)))

        val transfers = settle(advances, completed = emptyList())

        assertEquals(setOf(Transfer(from = b, to = a, amount = 1_000)), transfers.toSet())
    }

    @Test
    fun `2人が互いに立て替えた分は相殺して1件の送金にする`() {
        val advances = listOf(
            advance(amount = 2_000, payer = a, bearers = setOf(a, b)), // B は A に 1,000 円の借り
            advance(amount = 600, payer = b, bearers = setOf(a, b)), // A は B に 300 円の借り
        )

        val transfers = settle(advances, completed = emptyList())

        assertEquals(setOf(Transfer(from = b, to = a, amount = 700)), transfers.toSet())
    }

    @Test
    fun `済の送金で払い終えた分は、未済の送金に残らない`() {
        val advances = listOf(advance(amount = 2_000, payer = a, bearers = setOf(a, b)))
        val completed = listOf(Transfer(from = b, to = a, amount = 1_000))

        val transfers = settle(advances, completed)

        assertEquals(emptySet(), transfers.toSet())
    }

    @Test
    fun `割り切れない端数は支払者が負担し、他の負担者は切り捨てた額を送金する`() {
        // spec.md 第4章の例
        val advances = listOf(advance(amount = 1_000, payer = a, bearers = setOf(a, b, c)))

        val transfers = settle(advances, completed = emptyList())

        assertEquals(
            setOf(Transfer(from = b, to = a, amount = 333), Transfer(from = c, to = a, amount = 333)),
            transfers.toSet(),
        )
    }

    @Test
    fun `済にした後で立替がなくなると、払い戻しの送金が出る`() {
        // spec.md 第5章の例：C→A 3,000円を済にした後で立替を削除した
        val completed = listOf(Transfer(from = c, to = a, amount = 3_000))

        val transfers = settle(advances = emptyList(), completed)

        assertEquals(setOf(Transfer(from = a, to = c, amount = 3_000)), transfers.toSet())
    }
}
