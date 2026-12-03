package warikan.domain

/** 正しい入力値から立替を作る。テストの前提が崩れていれば失敗させる。 */
fun advance(amount: Int, payer: ParticipantId, bearers: Set<ParticipantId>): Advance =
    when (val result = Advance.of(amount, payer, bearers)) {
        is AdvanceResult.Created -> result.advance
        is AdvanceResult.Rejected -> error("テスト用の立替が不正です: ${result.errors}")
    }

/** 操作が成功した前提で、変更後のイベントを取り出す。 */
fun updated(result: EventResult): Event =
    when (result) {
        is EventResult.Updated -> result.event
        is EventResult.Rejected -> error("イベントの操作が拒否されました: ${result.error}")
    }

/** 「旅行」という名前で、[names] の参加者がいるイベントを作る。 */
fun eventWith(vararg names: String): Event = updated(Event.create(name = "旅行", participantNames = names.toList()))
