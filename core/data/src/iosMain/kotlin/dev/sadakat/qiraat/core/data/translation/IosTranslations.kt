package dev.sadakat.qiraat.core.data.translation

import dev.sadakat.qiraat.core.data.applicationSupportDirectory
import dev.sadakat.qiraat.core.domain.repository.Translations
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.suspendCancellableCoroutine
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.NSFileManager
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataTaskWithURL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The translations on this phone. */
fun createTranslations(scope: CoroutineScope): Translations = QuranEncTranslations(
    UrlSessionText,
    FileSystem.SYSTEM,
    fetchedDirectory("translations"),
    scope,
    Dispatchers.IO,
)

/** A folder for texts from the network. They can be fetched again, so it stays out of iCloud's backup. */
@OptIn(ExperimentalForeignApi::class)
internal fun fetchedDirectory(name: String): Path {
    val directory = applicationSupportDirectory().toString().toPath() / name
    FileSystem.SYSTEM.createDirectories(directory)
    NSURL.fileURLWithPath(directory.toString(), isDirectory = true)
        .setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
    return directory
}

/** [HttpText] over the system's shared session. */
@OptIn(BetaInteropApi::class)
internal object UrlSessionText : HttpText {

    private const val OK = 200L

    override suspend fun get(url: String): String = suspendCancellableCoroutine { continuation ->
        val address = NSURL(string = url)
        val task = NSURLSession.sharedSession.dataTaskWithURL(address) { data, response, error ->
            val status = (response as? NSHTTPURLResponse)?.statusCode
            val text = data?.takeIf { status == OK && it.length.toLong() <= MAX_TEXT_BYTES }
                ?.let { NSString.create(data = it, encoding = NSUTF8StringEncoding)?.toString() }
            if (text != null) {
                continuation.resume(text)
            } else {
                val reason = error?.localizedDescription ?: "$status"
                continuation.resumeWithException(IOException("$reason for $url"))
            }
        }
        continuation.invokeOnCancellation { task.cancel() }
        task.resume()
    }
}
