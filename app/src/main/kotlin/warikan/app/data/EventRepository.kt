package warikan.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import warikan.domain.AdvanceId
import warikan.domain.AdvanceSnapshot
import warikan.domain.CompletedTransfer
import warikan.domain.CompletedTransferId
import warikan.domain.Event
import warikan.domain.EventResult
import warikan.domain.EventSnapshot
import warikan.domain.Participant
import warikan.domain.ParticipantId
import warikan.domain.Transfer
import java.time.LocalDate

/**
 * イベントの保存と読み込み。ドメインの [Event] をテーブルに分けて保存する。
 * 未済の送金や集計は保存せず、読み込んだ [Event] から計算する。
 *
 * @param clock 今の時刻（エポックミリ秒）を返す。作成日時やアーカイブした日時に使う。
 */
class EventRepository(private val db: AppDatabase, private val clock: () -> Long) {
    private val dao = db.eventDao()

    /** 新しいイベントを保存し、保存先の ID を返す。 */
    suspend fun create(event: Event): Long = db.withTransaction {
        val now = clock()
        val snapshot = event.snapshot()
        val id = dao.insertEvent(
            EventRow(
                name = snapshot.name,
                isArchived = snapshot.isArchived,
                autoArchivedBy = snapshot.autoArchivedBy?.value,
                nextSerial = snapshot.nextSerial,
                createdAt = now,
                archivedAt = if (snapshot.isArchived) now else null,
                updatedAt = now,
            ),
        )
        insertChildren(id, snapshot)
        id
    }

    /** 保存されたイベントを読み込む。なければ null。 */
    suspend fun load(id: Long): Event? = db.withTransaction {
        dao.event(id)?.let { read(it) }
    }

    /** イベントを、保存されるたびに流す。削除されたら null。 */
    fun observe(id: Long): Flow<Event?> =
        dao.observeEvent(id).map { row -> row?.let { db.withTransaction { read(it) } } }

    /**
     * 保存されたイベントに [operation] を行い、成功したら保存する。結果をそのまま返す。
     * アーカイブした日時は、アーカイブされた時点で記録し、戻したら消す。
     */
    suspend fun update(id: Long, operation: (Event) -> EventResult): EventResult = db.withTransaction {
        val row = dao.event(id) ?: error("イベント $id がありません")
        val result = operation(read(row))
        if (result is EventResult.Updated) {
            val now = clock()
            val snapshot = result.event.snapshot()
            dao.updateEvent(
                row.copy(
                    name = snapshot.name,
                    isArchived = snapshot.isArchived,
                    autoArchivedBy = snapshot.autoArchivedBy?.value,
                    nextSerial = snapshot.nextSerial,
                    archivedAt = when {
                        !snapshot.isArchived -> null
                        row.isArchived -> row.archivedAt
                        else -> now
                    },
                    updatedAt = now,
                ),
            )
            deleteChildren(id)
            insertChildren(id, snapshot)
        }
        result
    }

    /** 通常のイベント（[archived] が true ならアーカイブしたイベント）の一覧を、変更のたびに流す。 */
    fun observeSummaries(archived: Boolean): Flow<List<EventSummary>> =
        dao.observeEvents().map { rows ->
            db.withTransaction {
                rows.filter { it.isArchived == archived }
                    .sortedByDescending { if (archived) it.archivedAt else it.createdAt }
                    .map { row -> summaryOf(row.id, read(row)) }
            }
        }

    /** 過去に入力した参加者名。イベント作成画面の候補に使う。 */
    suspend fun pastParticipantNames(): List<String> = dao.pastParticipantNames()

    /** イベントを削除する。 */
    suspend fun delete(id: Long) = dao.deleteEvent(id)

    private fun summaryOf(id: Long, event: Event) = EventSummary(
        id = id,
        name = event.name,
        participantCount = event.participants.size,
        advanceCount = event.advances.size,
        total = event.advances.sumOf { it.advance.amount },
        pendingCount = event.pendingTransfers.size,
    )

    private suspend fun read(row: EventRow): Event {
        val bearers = dao.bearers(row.id).groupBy({ it.advanceId }, { ParticipantId(it.participantId) })
        val snapshot = EventSnapshot(
            name = row.name,
            participants = dao.participants(row.id).map { Participant(ParticipantId(it.id), it.name) },
            advances = dao.advances(row.id).map {
                AdvanceSnapshot(
                    id = AdvanceId(it.id),
                    amount = it.amount,
                    payer = ParticipantId(it.payerId),
                    bearers = bearers[it.id].orEmpty().toSet(),
                    splitAll = it.splitAll,
                    date = LocalDate.ofEpochDay(it.epochDay),
                    title = it.title,
                    receipt = it.receipt,
                )
            },
            completedTransfers = dao.completedTransfers(row.id).map {
                CompletedTransfer(
                    CompletedTransferId(it.id),
                    Transfer(from = ParticipantId(it.fromId), to = ParticipantId(it.toId), amount = it.amount),
                )
            },
            isArchived = row.isArchived,
            autoArchivedBy = row.autoArchivedBy?.let(::CompletedTransferId),
            nextSerial = row.nextSerial,
        )
        return Event.fromSnapshot(snapshot)
    }

    private suspend fun deleteChildren(eventId: Long) {
        dao.deleteCompletedTransfers(eventId)
        dao.deleteBearers(eventId)
        dao.deleteAdvances(eventId)
        dao.deleteParticipants(eventId)
    }

    private suspend fun insertChildren(eventId: Long, snapshot: EventSnapshot) {
        dao.insertParticipants(
            snapshot.participants.mapIndexed { i, p -> ParticipantRow(eventId, p.id.value, p.name, position = i) },
        )
        dao.insertAdvances(
            snapshot.advances.mapIndexed { i, a ->
                AdvanceRow(eventId, a.id.value, a.amount, a.payer.value, a.splitAll, a.date.toEpochDay(), a.title, a.receipt, i)
            },
        )
        dao.insertBearers(
            snapshot.advances.flatMap { a -> a.bearers.map { AdvanceBearerRow(eventId, a.id.value, it.value) } },
        )
        dao.insertCompletedTransfers(
            snapshot.completedTransfers.mapIndexed { i, c ->
                CompletedTransferRow(eventId, c.id.value, c.transfer.from.value, c.transfer.to.value, c.transfer.amount, i)
            },
        )
    }
}
