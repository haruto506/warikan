package warikan.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import warikan.app.data.AppDatabase
import warikan.app.data.EventRepository
import warikan.app.data.ReceiptStore

class WarikanApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** アプリ全体で共有する部品をまとめて作る（手動 DI）。 */
class AppContainer(context: Context) {
    private val database = Room.databaseBuilder(context, AppDatabase::class.java, "warikan.db").build()

    val repository = EventRepository(database, clock = System::currentTimeMillis)

    val receipts = ReceiptStore(context)
}
