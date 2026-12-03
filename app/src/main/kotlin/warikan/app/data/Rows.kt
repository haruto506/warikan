package warikan.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** イベント1件。子のテーブルはイベントを削除するとまとめて消える。 */
@Entity(tableName = "events")
data class EventRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isArchived: Boolean,
    val autoArchivedBy: String?,
    val nextSerial: Int,
    /** 作成日時（エポックミリ秒）。イベント一覧の並び順に使う。 */
    val createdAt: Long,
    /** アーカイブした日時（エポックミリ秒）。アーカイブ一覧の並び順に使う。 */
    val archivedAt: Long?,
    /** 最後に保存した日時（エポックミリ秒）。変更の通知のため、保存のたびに更新する。 */
    val updatedAt: Long,
)

@Entity(
    tableName = "participants",
    primaryKeys = ["eventId", "id"],
    foreignKeys = [ForeignKey(EventRow::class, ["id"], ["eventId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("eventId")],
)
data class ParticipantRow(
    val eventId: Long,
    val id: String,
    val name: String,
    /** 参加者の並び順。 */
    val position: Int,
)

@Entity(
    tableName = "advances",
    primaryKeys = ["eventId", "id"],
    foreignKeys = [ForeignKey(EventRow::class, ["id"], ["eventId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("eventId")],
)
data class AdvanceRow(
    val eventId: Long,
    val id: String,
    val amount: Int,
    val payerId: String,
    val splitAll: Boolean,
    /** 立替の日付（エポック日）。 */
    val epochDay: Long,
    val title: String,
    val receipt: String?,
    val position: Int,
)

@Entity(
    tableName = "advance_bearers",
    primaryKeys = ["eventId", "advanceId", "participantId"],
    foreignKeys = [ForeignKey(EventRow::class, ["id"], ["eventId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("eventId")],
)
data class AdvanceBearerRow(
    val eventId: Long,
    val advanceId: String,
    val participantId: String,
)

@Entity(
    tableName = "completed_transfers",
    primaryKeys = ["eventId", "id"],
    foreignKeys = [ForeignKey(EventRow::class, ["id"], ["eventId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("eventId")],
)
data class CompletedTransferRow(
    val eventId: Long,
    val id: String,
    val fromId: String,
    val toId: String,
    val amount: Int,
    val position: Int,
)
