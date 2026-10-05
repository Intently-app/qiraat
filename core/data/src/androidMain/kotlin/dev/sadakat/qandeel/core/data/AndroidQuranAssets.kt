package dev.sadakat.qandeel.core.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/** [QuranAssets] over the app's assets, read on the IO dispatcher. */
class AndroidQuranAssets(private val context: Context) : QuranAssets {

    override suspend fun readText(path: String): String? = withContext(Dispatchers.IO) {
        try {
            context.assets.open(path).bufferedReader().use { it.readText() }
        } catch (e: FileNotFoundException) {
            // A reciter whose timings the pipeline has not bundled yet; the reader treats it as absent.
            logInfo(TAG, "No bundled asset $path", e)
            null
        }
    }
}

private const val TAG = "AndroidQuranAssets"

/** The Quran's assets of [this] context. */
fun Context.quranAssets(): QuranAssets = AndroidQuranAssets(this)

internal actual fun logInfo(tag: String, message: String, error: Throwable?) {
    if (error == null) Log.i(tag, message) else Log.i(tag, message, error)
}
