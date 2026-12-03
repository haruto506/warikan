package warikan.domain

/** 参加者を識別する値。 */
@JvmInline
value class ParticipantId(val value: String)

/** 立替を識別する値。 */
@JvmInline
value class AdvanceId(val value: String)

/** 済の送金を識別する値。 */
@JvmInline
value class CompletedTransferId(val value: String)
