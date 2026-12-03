package warikan.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Insert
    suspend fun insertEvent(row: EventRow): Long

    @Update
    suspend fun updateEvent(row: EventRow)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteEvent(id: Long)

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun event(id: Long): EventRow?

    @Query("SELECT * FROM events WHERE id = :id")
    fun observeEvent(id: Long): Flow<EventRow?>

    @Query("SELECT * FROM events")
    fun observeEvents(): Flow<List<EventRow>>

    @Query("SELECT * FROM participants WHERE eventId = :eventId ORDER BY position")
    suspend fun participants(eventId: Long): List<ParticipantRow>

    @Query("SELECT * FROM advances WHERE eventId = :eventId ORDER BY position")
    suspend fun advances(eventId: Long): List<AdvanceRow>

    @Query("SELECT * FROM advance_bearers WHERE eventId = :eventId")
    suspend fun bearers(eventId: Long): List<AdvanceBearerRow>

    @Query("SELECT * FROM completed_transfers WHERE eventId = :eventId ORDER BY position")
    suspend fun completedTransfers(eventId: Long): List<CompletedTransferRow>

    /** 過去の参加者名。最近作ったイベントの名前から、イベント内の並び順で返す。 */
    @Query(
        """
        SELECT p.name FROM participants p JOIN events e ON e.id = p.eventId
        GROUP BY p.name
        ORDER BY MAX(e.createdAt) DESC, MIN(p.position) ASC
        """,
    )
    suspend fun pastParticipantNames(): List<String>

    @Insert
    suspend fun insertParticipants(rows: List<ParticipantRow>)

    @Insert
    suspend fun insertAdvances(rows: List<AdvanceRow>)

    @Insert
    suspend fun insertBearers(rows: List<AdvanceBearerRow>)

    @Insert
    suspend fun insertCompletedTransfers(rows: List<CompletedTransferRow>)

    @Query("DELETE FROM participants WHERE eventId = :eventId")
    suspend fun deleteParticipants(eventId: Long)

    @Query("DELETE FROM advances WHERE eventId = :eventId")
    suspend fun deleteAdvances(eventId: Long)

    @Query("DELETE FROM advance_bearers WHERE eventId = :eventId")
    suspend fun deleteBearers(eventId: Long)

    @Query("DELETE FROM completed_transfers WHERE eventId = :eventId")
    suspend fun deleteCompletedTransfers(eventId: Long)
}
