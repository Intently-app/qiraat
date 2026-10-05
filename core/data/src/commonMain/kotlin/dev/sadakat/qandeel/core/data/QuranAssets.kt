package dev.sadakat.qandeel.core.data

/**
 * The Quran's bundled JSON assets (text, timings, word meanings), addressed by the same relative
 * paths on every platform: "quran/surahs.json", "quran/text/001.json",
 * "quran/timing/ar.alafasy/002.json", … Android reads them from its assets; iOS from the folder
 * the Xcode build copies into the app bundle.
 */
fun interface QuranAssets {

    /**
     * The text of the file at [path], read off the caller's thread (the reader asks from the main
     * thread), or null when this bundle holds no such file (a reciter whose timings are not bundled).
     */
    suspend fun readText(path: String): String?
}
