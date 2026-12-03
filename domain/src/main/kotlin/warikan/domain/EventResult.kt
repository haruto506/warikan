package warikan.domain

/** イベントの操作の結果。 */
sealed interface EventResult {
    data class Updated(val event: Event) : EventResult
    data class Rejected(val error: EventError) : EventResult
}

/** イベントの操作の誤り。 */
sealed interface EventError {
    /** 同じ名前の参加者がすでにいる。 */
    data class DuplicateParticipantName(val name: String) : EventError

    /** 参加者名が空欄、または長すぎる。 */
    data object InvalidParticipantName : EventError

    /** イベント名が空欄、または長すぎる。 */
    data object InvalidEventName : EventError

    /** 参加者が1人もいない。 */
    data object NoParticipants : EventError

    /** 立替の入力値が不正。 */
    data class InvalidAdvance(val errors: Set<AdvanceError>) : EventError

    /** イベントの参加者ではない人が指定された。 */
    data object UnknownParticipant : EventError

    /** 指定された立替がない。 */
    data object UnknownAdvance : EventError

    /** 指定された済の送金がない。 */
    data object UnknownCompletedTransfer : EventError

    /** 指定された送金が、今の未済の送金の中にない。 */
    data object NotPendingTransfer : EventError

    /** アーカイブしたイベントは閲覧のみで、変更できない。 */
    data object Archived : EventError

    /** 自動でアーカイブされた状態ではないため、取り消せない。 */
    data object NotAutoArchived : EventError

    /** 参加者が [advances] の立替に関わっているため削除できない。 */
    data class ParticipantInUse(val advances: List<AdvanceId>) : EventError

    /** 最後の1人の参加者は削除できない。 */
    data object LastParticipant : EventError

    /** 参加者が済の送金に含まれているため削除できない。 */
    data object ParticipantHasCompletedTransfers : EventError
}

/** この誤りで拒否した結果。 */
internal fun EventError.rejected(): EventResult.Rejected = EventResult.Rejected(this)
