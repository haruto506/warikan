package warikan.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class SummarizeTest {
    private val a = ParticipantId("A")
    private val b = ParticipantId("B")
    private val c = ParticipantId("C")

    @Test
    fun `支払者の負担額には割り切れない端数が含まれる`() {
        // spec.md 第4章の例：A の負担は 334 円
        val advances = listOf(advance(amount = 1_000, payer = a, bearers = setOf(a, b, c)))

        val totals = summarize(advances)

        assertEquals(
            mapOf(
                a to Totals(paid = 1_000, burden = 334),
                b to Totals(paid = 0, burden = 333),
                c to Totals(paid = 0, burden = 333),
            ),
            totals,
        )
    }

    @Test
    fun `負担者でない支払者の負担額は、端数があっても0円になる`() {
        val d = ParticipantId("D")
        val advances = listOf(advance(amount = 1_000, payer = a, bearers = setOf(b, c, d)))

        val totals = summarize(advances)

        assertEquals(Totals(paid = 1_000, burden = 0), totals[a])
    }
}
