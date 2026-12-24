package dev.sadakat.qiraat.core.data.translation

import android.content.Context
import dev.sadakat.qiraat.core.domain.repository.Translations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toOkioPath
import okio.buffer
import okio.source
import java.net.HttpURLConnection
import java.net.URL

/** The translations on this phone. They can be fetched again, so they stay out of the user's backup. */
fun androidTranslations(context: Context): Translations = QuranEncTranslations(
    http = UrlConnectionText,
    files = FileSystem.SYSTEM,
    directory = context.noBackupFilesDir.toOkioPath() / "translations",
    scope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    io = Dispatchers.IO,
)

/** [HttpText] over the platform's own client; always called on an IO thread. */
internal object UrlConnectionText : HttpText {

    private const val TIMEOUT_MS = 60_000

    override suspend fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("${connection.responseCode} for $url")
            }
            connection.inputStream.source().buffer().use { text ->
                if (text.request(MAX_TEXT_BYTES + 1)) throw IOException("Too large: $url")
                text.readUtf8()
            }
        } finally {
            connection.disconnect()
        }
    }
}
