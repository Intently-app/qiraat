package dev.sadakat.qandeel.core.data.settings

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

/** One Preferences DataStore per process; the delegate keeps a single instance for the file. */
internal val Context.quranDataStore by preferencesDataStore(name = "quran_settings")

/** The settings in this app's `quran_settings` Preferences DataStore. */
fun quranSettings(context: Context): DataStoreQuranSettings = DataStoreQuranSettings(context.quranDataStore)
