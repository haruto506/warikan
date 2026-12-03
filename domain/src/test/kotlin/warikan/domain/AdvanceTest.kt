package warikan.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AdvanceTest {
    private val a = ParticipantId("A")
    private val b = ParticipantId("B")

    @Test
    fun `金額が0円の立替は作れない`() {
        val result = Advance.of(amount = 0, payer = a, bearers = setOf(a, b))

        assertEquals(AdvanceResult.Rejected(setOf(AdvanceError.AMOUNT_TOO_SMALL)), result)
    }

    @Test
    fun `金額は9,999,999円までで、10,000,000円の立替は作れない`() {
        val atLimit = Advance.of(amount = 9_999_999, payer = a, bearers = setOf(a, b))
        val overLimit = Advance.of(amount = 10_000_000, payer = a, bearers = setOf(a, b))

        assertIs<AdvanceResult.Created>(atLimit)
        assertEquals(AdvanceResult.Rejected(setOf(AdvanceError.AMOUNT_TOO_LARGE)), overLimit)
    }

    @Test
    fun `負担者がいない立替は作れず、他の誤りと一緒に返される`() {
        val result = Advance.of(amount = 0, payer = a, bearers = emptySet())

        assertEquals(
            AdvanceResult.Rejected(setOf(AdvanceError.AMOUNT_TOO_SMALL, AdvanceError.NO_BEARERS)),
            result,
        )
    }
}
