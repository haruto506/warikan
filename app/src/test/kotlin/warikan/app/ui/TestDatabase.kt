package warikan.app.ui

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import warikan.app.data.AppDatabase

/** テスト用のメモリ上のデータベース。 */
fun inMemoryDatabase(): AppDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
