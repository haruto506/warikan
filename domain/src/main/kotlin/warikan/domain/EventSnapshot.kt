package warikan.domain

import java.time.LocalDate

/**
 * イベントの状態をそのまま書き出したもの。保存と復元に使う。
 * 計算で求める値（未済の送金・集計）は含まない。
 */
data class EventSnapshot(
    val name: String,
    val participants: List<Participant>,
    val advances: List<AdvanceSnapshot>,
    val completedTransfers: List<CompletedTransfer>,
    val isArchived: Boolean,
    val autoArchivedBy: CompletedTransferId?,
    val nextSerial: Int,
)

/** 立替1件の状態。 */
data class AdvanceSnapshot(
    val id: AdvanceId,
    val amount: Int,
    val payer: ParticipantId,
    val bearers: Set<ParticipantId>,
    val splitAll: Boolean,
    val date: LocalDate,
    val title: String,
    val receipt: String?,
)
