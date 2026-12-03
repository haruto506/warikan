package warikan.domain

/**
 * 立替。[payer]（支払者）が [amount] 円を払い、[bearers]（負担者）で均等に割る。
 * 不正な立替が存在しないよう、[Advance.of] でのみ作れる。
 */
@ConsistentCopyVisibility
data class Advance private constructor(
    val amount: Int,
    val payer: ParticipantId,
    val bearers: Set<ParticipantId>,
) {
    /**
     * 負担者ごとの負担額。支払者以外は金額を負担者数で割って切り捨てた額を負担する。
     * 支払者が負担者でもある場合、残り（端数を含む）が支払者の負担になる。
     * 支払者が負担者でない場合、端数は誰の負担にもならず、支払者が受け取る額が減る。
     */
    val shares: Map<ParticipantId, Int>
        get() {
            val share = amount / bearers.size
            val others = bearers - payer
            return bearers.associateWith { bearer ->
                if (bearer == payer) amount - share * others.size else share
            }
        }

    /** [id] がこの立替の支払者または負担者かどうか。 */
    fun involves(id: ParticipantId): Boolean = id == payer || id in bearers

    /** 負担者を [bearer] だけ増やした立替を返す。 */
    internal fun withBearer(bearer: ParticipantId): Advance = copy(bearers = bearers + bearer)

    companion object {
        /** 立替1件の金額の上限（円）。 */
        const val MAX_AMOUNT = 9_999_999

        /** 入力値をチェックして立替を作る。不正な項目があれば [AdvanceResult.Rejected] を返す。 */
        fun of(amount: Int, payer: ParticipantId, bearers: Set<ParticipantId>): AdvanceResult {
            val errors = buildSet {
                if (amount < 1) add(AdvanceError.AMOUNT_TOO_SMALL)
                if (amount > MAX_AMOUNT) add(AdvanceError.AMOUNT_TOO_LARGE)
                if (bearers.isEmpty()) add(AdvanceError.NO_BEARERS)
            }
            if (errors.isNotEmpty()) return AdvanceResult.Rejected(errors)
            return AdvanceResult.Created(Advance(amount, payer, bearers))
        }
    }
}

/** [Advance.of] の結果。 */
sealed interface AdvanceResult {
    data class Created(val advance: Advance) : AdvanceResult
    data class Rejected(val errors: Set<AdvanceError>) : AdvanceResult
}

/** 立替の入力値の誤り。 */
enum class AdvanceError {
    /** 金額が1円未満。 */
    AMOUNT_TOO_SMALL,

    /** 金額が [Advance.MAX_AMOUNT] を超える。 */
    AMOUNT_TOO_LARGE,

    /** 負担者が1人もいない。 */
    NO_BEARERS,
}
