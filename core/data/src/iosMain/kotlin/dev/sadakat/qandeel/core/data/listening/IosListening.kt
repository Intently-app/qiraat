package dev.sadakat.qandeel.core.data.listening

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.sadakat.qandeel.core.data.applicationSupportDirectory

/**
 * The listening history on iOS: the same `quran.db` (and schema) as Android's, under Application
 * Support with the bundled SQLite driver. Build one per process.
 */
fun createListeningHistory(): RoomListeningHistory = RoomListeningHistory(
    Room.databaseBuilder<QuranDatabase>(name = databasePath().toString())
        .setDriver(BundledSQLiteDriver())
        .build(),
)

/** This app's `quran.db` — the same file name on every platform. */
internal fun databasePath() = applicationSupportDirectory() / "quran.db"
