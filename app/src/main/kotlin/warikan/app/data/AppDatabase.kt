package warikan.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [EventRow::class, ParticipantRow::class, AdvanceRow::class, AdvanceBearerRow::class, CompletedTransferRow::class],
    version = 1,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
}
