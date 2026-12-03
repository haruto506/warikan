package warikan.domain

/** 送金。[from] から [to] へ [amount] 円を払う。 */
data class Transfer(
    val from: ParticipantId,
    val to: ParticipantId,
    val amount: Int,
) {
    /** [id] がこの送金の払う側または受け取る側かどうか。 */
    fun involves(id: ParticipantId): Boolean = id == from || id == to
}

/** 参加者1人の集計。[paid] は支払額、[burden] は負担額（支払者が負担者でもある立替では端数を含む）。 */
data class Totals(val paid: Int, val burden: Int)

/**
 * 精算する。[advances]（立替）と [completed]（済の送金）から、未済の送金を返す。
 * 2人の組ごとに貸し借りを相殺するだけで、第三者を経由した送金のまとめはしない（ADR-0001）。
 */
fun settle(advances: List<Advance>, completed: List<Transfer>): List<Transfer> {
    val ledger = PairLedger()
    for (advance in advances) {
        for ((bearer, share) in advance.shares) {
            if (bearer != advance.payer) ledger.owe(debtor = bearer, creditor = advance.payer, amount = share)
        }
    }
    for (transfer in completed) {
        // 払った分だけ、受け取った側が払った側に借りを負ったのと同じになる
        ledger.owe(debtor = transfer.to, creditor = transfer.from, amount = transfer.amount)
    }
    return ledger.transfers()
}

/** 参加者ごとの支払額と負担額を集計する。立替に関わる参加者だけが含まれる。 */
fun summarize(advances: List<Advance>): Map<ParticipantId, Totals> {
    val paid = mutableMapOf<ParticipantId, Int>()
    val burden = mutableMapOf<ParticipantId, Int>()
    for (advance in advances) {
        paid.merge(advance.payer, advance.amount, Int::plus)
        for ((bearer, share) in advance.shares) burden.merge(bearer, share, Int::plus)
    }
    return (paid.keys + burden.keys).associateWith { id ->
        Totals(paid = paid[id] ?: 0, burden = burden[id] ?: 0)
    }
}

/** 2人の組ごとの貸し借りを、向きを考えて合計する。 */
private class PairLedger {
    // キーは (小さい方の ID, 大きい方の ID)。値が正なら first が second に借りている。
    private val balances = mutableMapOf<Pair<ParticipantId, ParticipantId>, Int>()

    fun owe(debtor: ParticipantId, creditor: ParticipantId, amount: Int) {
        if (debtor.value < creditor.value) {
            balances.merge(debtor to creditor, amount, Int::plus)
        } else {
            balances.merge(creditor to debtor, -amount, Int::plus)
        }
    }

    fun transfers(): List<Transfer> = balances.mapNotNull { (pair, balance) ->
        val (first, second) = pair
        when {
            balance > 0 -> Transfer(from = first, to = second, amount = balance)
            balance < 0 -> Transfer(from = second, to = first, amount = -balance)
            else -> null
        }
    }
}
