package warikan.domain

import java.text.BreakIterator
import java.time.LocalDate

/** 参加者。 */
data class Participant(val id: ParticipantId, val name: String)

/** 立替の負担者の指定。 */
sealed interface Bearers {
    /** 全員で均等に割る。参加者を追加したときに加えるかどうかの確認対象になる。 */
    data object All : Bearers

    /** 一部の人だけで均等に割る。 */
    data class Only(val ids: Set<ParticipantId>) : Bearers
}

/** 立替の入力内容。 */
data class AdvanceInput(
    val amount: Int,
    val payer: ParticipantId,
    val bearers: Bearers,
    val date: LocalDate,
    val title: String,
    val receipt: String?,
)

/** イベントに記録された立替。[splitAll] は「全員で割る」立替かどうか。 */
data class AdvanceEntry(
    val id: AdvanceId,
    val advance: Advance,
    val splitAll: Boolean,
    val date: LocalDate,
    val title: String,
    val receipt: String?,
)

/** 済の送金。 */
data class CompletedTransfer(val id: CompletedTransferId, val transfer: Transfer)

/**
 * イベント。まとめて精算する単位。変更できない値で、各操作は変更後のイベントを [EventResult] で返す。
 */
@ConsistentCopyVisibility
data class Event private constructor(
    val name: String,
    val participants: List<Participant>,
    val advances: List<AdvanceEntry>,
    val completedTransfers: List<CompletedTransfer>,
    val isArchived: Boolean,
    /** 自動アーカイブのきっかけになった済の送金。手動でアーカイブした場合や、アーカイブ中でない場合は null。 */
    private val autoArchivedBy: CompletedTransferId?,
    /** 参加者・立替・済の送金の ID に使う、イベント内で共通の連番の次の値。 */
    private val nextSerial: Int,
) {
    // ---- 照会 ----

    /** 最後の未済を済にしたことで、自動でアーカイブされた状態かどうか。 */
    val isAutoArchived: Boolean
        get() = autoArchivedBy != null

    /** 未済の送金。 */
    val pendingTransfers: List<Transfer>
        get() = settle(advances.map { it.advance }, completed = completedTransfers.map { it.transfer })

    /** 参加者ごとの支払額と負担額。立替に関わっていない参加者は0円になる。 */
    val totals: Map<ParticipantId, Totals>
        get() {
            val summary = summarize(advances.map { it.advance })
            return participants.associate { it.id to (summary[it.id] ?: Totals(paid = 0, burden = 0)) }
        }

    // ---- イベント ----

    /** イベント名を変更する。名前のルールは作成時と同じ。 */
    fun rename(name: String): EventResult = ifEditable {
        val trimmed = name.trim()
        if (!isValidEventName(trimmed)) return EventError.InvalidEventName.rejected()
        EventResult.Updated(copy(name = trimmed))
    }

    // ---- 参加者 ----

    /** 参加者を追加する。[joinSplitAll] が true なら「全員で割る」立替の負担者にも加える。 */
    fun addParticipant(name: String, joinSplitAll: Boolean): EventResult = ifEditable {
        val trimmed = name.trim()
        participantNameError(trimmed, taken = participants.map { it.name })?.let { return it.rejected() }
        val participant = Participant(ParticipantId("p$nextSerial"), trimmed)
        val updatedAdvances = advances.map { entry ->
            when {
                !entry.splitAll -> entry
                joinSplitAll -> entry.copy(advance = entry.advance.withBearer(participant.id))
                // 加えない場合、その立替は「一部の人だけで均等」に変わる
                else -> entry.copy(splitAll = false)
            }
        }
        EventResult.Updated(
            copy(participants = participants + participant, advances = updatedAdvances, nextSerial = nextSerial + 1),
        )
    }

    /** 参加者の名前を変更する。 */
    fun renameParticipant(id: ParticipantId, name: String): EventResult = ifEditable {
        if (participants.none { it.id == id }) return EventError.UnknownParticipant.rejected()
        val trimmed = name.trim()
        val others = participants.filter { it.id != id }.map { it.name }
        participantNameError(trimmed, taken = others)?.let { return it.rejected() }
        EventResult.Updated(copy(participants = participants.map { if (it.id == id) it.copy(name = trimmed) else it }))
    }

    /** 参加者を削除する。立替や済の送金に関わっている参加者と、最後の1人は削除できない。 */
    fun removeParticipant(id: ParticipantId): EventResult = ifEditable {
        if (participants.size == 1) return EventError.LastParticipant.rejected()
        val involved = advances.filter { it.advance.involves(id) }
        if (involved.isNotEmpty()) return EventError.ParticipantInUse(involved.map { it.id }).rejected()
        if (completedTransfers.any { it.transfer.involves(id) }) {
            return EventError.ParticipantHasCompletedTransfers.rejected()
        }
        EventResult.Updated(copy(participants = participants.filter { it.id != id }))
    }

    // ---- 立替 ----

    /** 立替を追加する。 */
    fun addAdvance(input: AdvanceInput): EventResult = ifEditable {
        withValidEntry(AdvanceId("a$nextSerial"), input) { entry ->
            copy(advances = advances + entry, nextSerial = nextSerial + 1)
        }
    }

    /** 立替を編集する。済の送金は残り、未済の送金が計算し直される。 */
    fun editAdvance(id: AdvanceId, input: AdvanceInput): EventResult = ifEditable {
        if (advances.none { it.id == id }) return EventError.UnknownAdvance.rejected()
        withValidEntry(id, input) { entry ->
            copy(advances = advances.map { if (it.id == id) entry else it })
        }
    }

    /** 立替を削除する。済の送金は残り、未済の送金が計算し直される。 */
    fun removeAdvance(id: AdvanceId): EventResult = ifEditable {
        if (advances.none { it.id == id }) return EventError.UnknownAdvance.rejected()
        EventResult.Updated(copy(advances = advances.filterNot { it.id == id }))
    }

    // ---- 送金 ----

    /** 未済の送金を済にする。最後の未済を済にした時点で自動でアーカイブする（spec.md 第7章）。 */
    fun markCompleted(transfer: Transfer): EventResult = ifEditable {
        if (transfer !in pendingTransfers) return EventError.NotPendingTransfer.rejected()
        val completed = CompletedTransfer(CompletedTransferId("t$nextSerial"), transfer)
        val updated = copy(completedTransfers = completedTransfers + completed, nextSerial = nextSerial + 1)
        if (updated.pendingTransfers.isNotEmpty()) return EventResult.Updated(updated)
        EventResult.Updated(updated.copy(isArchived = true, autoArchivedBy = completed.id))
    }

    /** 済を外し、その送金を未済に戻す。 */
    fun unmarkCompleted(id: CompletedTransferId): EventResult = ifEditable {
        if (completedTransfers.none { it.id == id }) return EventError.UnknownCompletedTransfer.rejected()
        EventResult.Updated(copy(completedTransfers = completedTransfers.filterNot { it.id == id }))
    }

    // ---- アーカイブ ----

    /** 手動でアーカイブする。未済の送金が残っていてもよい。 */
    fun archive(): EventResult = EventResult.Updated(copy(isArchived = true))

    /** アーカイブから戻し、編集できる状態にする。 */
    fun restore(): EventResult = EventResult.Updated(copy(isArchived = false, autoArchivedBy = null))

    /** 自動アーカイブを取り消す。きっかけになった済を外し、通常の状態に戻す（screens.html D4）。 */
    fun undoAutoArchive(): EventResult {
        val trigger = autoArchivedBy ?: return EventError.NotAutoArchived.rejected()
        return EventResult.Updated(
            copy(
                completedTransfers = completedTransfers.filterNot { it.id == trigger },
                isArchived = false,
                autoArchivedBy = null,
            ),
        )
    }

    // ---- 保存 ----

    /** 保存のために、今の状態を書き出す。 */
    fun snapshot(): EventSnapshot = EventSnapshot(
        name = name,
        participants = participants,
        advances = advances.map {
            AdvanceSnapshot(
                id = it.id,
                amount = it.advance.amount,
                payer = it.advance.payer,
                bearers = it.advance.bearers,
                splitAll = it.splitAll,
                date = it.date,
                title = it.title,
                receipt = it.receipt,
            )
        },
        completedTransfers = completedTransfers,
        isArchived = isArchived,
        autoArchivedBy = autoArchivedBy,
        nextSerial = nextSerial,
    )

    // ---- 内部 ----

    /** アーカイブ中なら [EventError.Archived] を返し、そうでなければ [operation] を実行する。 */
    private inline fun ifEditable(operation: () -> EventResult): EventResult =
        if (isArchived) EventError.Archived.rejected() else operation()

    /**
     * [input] をチェックして ID が [id] の立替を作り、[apply] で反映したイベントを返す。
     * 入力に誤りがあれば拒否の結果を返す。
     */
    private inline fun withValidEntry(id: AdvanceId, input: AdvanceInput, apply: (AdvanceEntry) -> Event): EventResult {
        val known = participants.map { it.id }.toSet()
        val bearerIds = when (val bearers = input.bearers) {
            Bearers.All -> known
            is Bearers.Only -> bearers.ids
        }
        if (input.payer !in known || !known.containsAll(bearerIds)) {
            return EventError.UnknownParticipant.rejected()
        }
        val advance = when (val result = Advance.of(input.amount, input.payer, bearerIds)) {
            is AdvanceResult.Created -> result.advance
            is AdvanceResult.Rejected -> return EventError.InvalidAdvance(result.errors).rejected()
        }
        val entry = AdvanceEntry(
            id = id,
            advance = advance,
            // 誰も外していなければ「全員で割る」立替になる（spec.md 第4章）
            splitAll = bearerIds == known,
            date = input.date,
            title = input.title,
            receipt = input.receipt,
        )
        return EventResult.Updated(apply(entry))
    }

    companion object {
        /** イベント名の最大文字数。 */
        const val MAX_NAME_LENGTH = 30

        /** 参加者名の最大文字数。 */
        const val MAX_PARTICIPANT_NAME_LENGTH = 20

        /** イベントを作る。名前は前後の空白を除いて扱う。 */
        fun create(name: String, participantNames: List<String>): EventResult {
            val eventName = name.trim()
            if (!isValidEventName(eventName)) return EventError.InvalidEventName.rejected()
            if (participantNames.isEmpty()) return EventError.NoParticipants.rejected()
            val names = participantNames.map { it.trim() }
            names.forEachIndexed { i, n ->
                participantNameError(n, taken = names.take(i))?.let { return it.rejected() }
            }
            val participants = names.mapIndexed { i, n -> Participant(ParticipantId("p${i + 1}"), n) }
            val event = Event(
                name = eventName,
                participants = participants,
                advances = emptyList(),
                completedTransfers = emptyList(),
                isArchived = false,
                autoArchivedBy = null,
                nextSerial = participants.size + 1,
            )
            return EventResult.Updated(event)
        }

        /**
         * 保存しておいた状態からイベントを作り直す。
         * 立替の金額や負担者が壊れている場合は [IllegalArgumentException] を投げる。
         */
        fun fromSnapshot(snapshot: EventSnapshot): Event = Event(
            name = snapshot.name,
            participants = snapshot.participants,
            advances = snapshot.advances.map { s ->
                val advance = when (val result = Advance.of(s.amount, s.payer, s.bearers)) {
                    is AdvanceResult.Created -> result.advance
                    is AdvanceResult.Rejected -> throw IllegalArgumentException("立替 ${s.id} が壊れています: ${result.errors}")
                }
                AdvanceEntry(s.id, advance, s.splitAll, s.date, s.title, s.receipt)
            },
            completedTransfers = snapshot.completedTransfers,
            isArchived = snapshot.isArchived,
            autoArchivedBy = snapshot.autoArchivedBy,
            nextSerial = snapshot.nextSerial,
        )

        /** 前後の空白を除いたイベント名 [name] が、1文字以上 [MAX_NAME_LENGTH] 文字以下かどうか。 */
        private fun isValidEventName(name: String): Boolean =
            name.isNotEmpty() && name.visibleLength() <= MAX_NAME_LENGTH

        /** 前後の空白を除いた参加者名 [name] の誤りを返す。[taken] は既にいる参加者の名前。 */
        private fun participantNameError(name: String, taken: Collection<String>): EventError? = when {
            name.isEmpty() || name.visibleLength() > MAX_PARTICIPANT_NAME_LENGTH -> EventError.InvalidParticipantName
            name in taken -> EventError.DuplicateParticipantName(name)
            else -> null
        }
    }
}

/** 見た目の文字数。組み合わせの絵文字なども1文字として数える。 */
private fun String.visibleLength(): Int {
    val iterator = BreakIterator.getCharacterInstance().also { it.setText(this) }
    var count = 0
    while (iterator.next() != BreakIterator.DONE) count++
    return count
}
