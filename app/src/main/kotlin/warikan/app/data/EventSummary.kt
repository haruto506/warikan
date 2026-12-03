package warikan.app.data

/** イベント一覧（S1・S7）の1行分。 */
data class EventSummary(
    val id: Long,
    val name: String,
    val participantCount: Int,
    val advanceCount: Int,
    /** 立替の合計（円）。 */
    val total: Int,
    /** 未済の送金の件数。 */
    val pendingCount: Int,
)
