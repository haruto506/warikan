package warikan.app.ui

import warikan.domain.AdvanceError
import warikan.domain.Event
import warikan.domain.EventError
import warikan.domain.ParticipantId
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 金額の表示。例：¥3,000 */
fun yen(amount: Int): String = "¥" + String.format(Locale.JAPAN, "%,d", amount)

private val dayFormat = DateTimeFormatter.ofPattern("M/d（E）", Locale.JAPAN)
private val shortDayFormat = DateTimeFormatter.ofPattern("M/d", Locale.JAPAN)
private val fullDayFormat = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.JAPAN)

/** 日付の見出し。例：12/02（火） */
fun LocalDate.dayLabel(): String = format(dayFormat)

/** 短い日付。例：12/2 */
fun LocalDate.shortLabel(): String = format(shortDayFormat)

/** 入力欄の日付。例：2026/12/02 */
fun LocalDate.fullLabel(): String = format(fullDayFormat)

/** 参加者の ID から名前を引く。 */
fun Event.nameOf(id: ParticipantId): String = participants.firstOrNull { it.id == id }?.name ?: "？"

/** 立替の名目。空欄なら「（名目なし）」。 */
fun titleOrPlaceholder(title: String): String = title.ifBlank { "（名目なし）" }

/** 操作が拒否された理由の説明。 */
fun errorMessage(error: EventError): String = when (error) {
    is EventError.DuplicateParticipantName -> "「${error.name}」はすでに参加者にいます。"
    EventError.InvalidParticipantName -> "参加者名は1〜20文字で入力してください。"
    EventError.InvalidEventName -> "イベント名は1〜30文字で入力してください。"
    EventError.NoParticipants -> "参加者を1人以上追加してください。"
    is EventError.InvalidAdvance -> error.errors.joinToString("\n") { advanceErrorMessage(it) }
    EventError.UnknownParticipant -> "参加者が見つかりません。画面を開き直してください。"
    EventError.UnknownAdvance -> "立替が見つかりません。画面を開き直してください。"
    EventError.UnknownCompletedTransfer -> "送金が見つかりません。画面を開き直してください。"
    EventError.NotPendingTransfer -> "この送金はすでに変わっています。画面を開き直してください。"
    EventError.Archived -> "アーカイブしたイベントは変更できません。"
    EventError.NotAutoArchived -> "元に戻せません。"
    is EventError.ParticipantInUse -> "この参加者は立替に関わっているため削除できません。"
    EventError.LastParticipant -> "最後の1人は削除できません。"
    EventError.ParticipantHasCompletedTransfers -> "この参加者は済の送金に含まれているため削除できません。"
}

fun advanceErrorMessage(error: AdvanceError): String = when (error) {
    AdvanceError.AMOUNT_TOO_SMALL -> "金額は1円以上で入力してください。"
    AdvanceError.AMOUNT_TOO_LARGE -> "金額は9,999,999円以下で入力してください。"
    AdvanceError.NO_BEARERS -> "負担者を1人以上選んでください。"
}
