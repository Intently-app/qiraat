package dev.sadakat.qiraat.core.data.listening

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.sadakat.qiraat.core.data.applicationSupportDirectory

/**
 * The listening history on iOS: the same `quran.db` (and schema) as Android's, under Application
 * Support with the bundled SQLite driver. Build one per process.
 */
fun createListeningHistory(): RoomListeningHistory = RoomListeningHistory(database)

/** The passages saved from Reels, in the same `quran.db`. */
fun createSavedPassages(): RoomSavedPassages = RoomSavedPassages(database)

/** One database per process, shared by the listening history and the saved passages. */
private val database: QuranDatabase by lazy {
    Room.databaseBuilder<QuranDatabase>(name = databasePath().toString())
        .setDriver(BundledSQLiteDriver())
        .build()
}

/** This app's `quran.db` — the same file name on every platform. */
internal fun databasePath() = applicationSupportDirectory() / "quran.db"
