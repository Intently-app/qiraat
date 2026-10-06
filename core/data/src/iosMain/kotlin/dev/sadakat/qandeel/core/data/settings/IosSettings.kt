package dev.sadakat.qandeel.core.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.sadakat.qandeel.core.data.applicationSupportDirectory

/**
 * The settings on iOS: the same `quran_settings` Preferences DataStore file Android keeps under
 * `files/datastore`, under Application Support. One per process; the factory keeps the file.
 */
fun createQuranSettings(): DataStoreQuranSettings = DataStoreQuranSettings(
    PreferenceDataStoreFactory.createWithPath(
        // Corruption spills to a temporary scratch file, as DataStore's Android builder does.
        corruptionHandler = null,
        migrations = emptyList(),
        produceFile = { applicationSupportDirectory() / "datastore/quran_settings.preferences_pb" },
    ),
)
