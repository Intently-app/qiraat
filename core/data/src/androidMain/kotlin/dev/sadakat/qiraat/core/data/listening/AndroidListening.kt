package dev.sadakat.qiraat.core.data.listening

import android.content.Context
import androidx.room.Room

/** The listening history in this app's `quran.db`. Build one per process (it is a DI singleton). */
fun RoomListeningHistory.Companion.create(context: Context): RoomListeningHistory =
    RoomListeningHistory(quranDatabase(context.applicationContext))

/** The passages saved from Reels, in the same `quran.db`. */
fun RoomSavedPassages.Companion.create(context: Context): RoomSavedPassages =
    RoomSavedPassages(quranDatabase(context.applicationContext))

@Volatile private var database: QuranDatabase? = null

/**
 * This app's database, `quran.db` — the same file name on every platform. One per process, shared by
 * the listening history and the saved passages, so each sees the other's writes.
 */
internal fun quranDatabase(context: Context): QuranDatabase = database ?: synchronized(QuranDatabase::class) {
    database ?: Room.databaseBuilder(context, QuranDatabase::class.java, "quran.db").build().also { database = it }
}
