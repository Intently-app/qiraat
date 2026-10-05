package dev.sadakat.qandeel.core.data.listening

import android.content.Context
import androidx.room.Room

/** The listening history in this app's `quran.db`. Build one per process (it is a DI singleton). */
fun RoomListeningHistory.Companion.create(context: Context): RoomListeningHistory =
    RoomListeningHistory(quranDatabase(context.applicationContext))

/** This app's database, `quran.db` — the same file name on every platform. */
internal fun quranDatabase(context: Context): QuranDatabase =
    Room.databaseBuilder(context, QuranDatabase::class.java, "quran.db").build()
