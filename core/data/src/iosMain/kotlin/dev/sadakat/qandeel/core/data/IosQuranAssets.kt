package dev.sadakat.qandeel.core.data

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSLog
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfFile

/**
 * [QuranAssets] over the folder the Xcode build copies into the app bundle (`Qandeel.app/quran/…`),
 * read off the main thread. The paths are the same as Android's assets ("quran/text/001.json").
 */
class IosQuranAssets : QuranAssets {

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun readText(path: String): String? = withContext(Dispatchers.Default) {
        val data = NSData.dataWithContentsOfFile(NSBundle.mainBundle.bundlePath + "/" + path)
        data?.bytes?.readBytes(data.length.toInt())?.decodeToString()
    }
}

internal actual fun logInfo(tag: String, message: String, error: Throwable?) {
    // %@ (not %s): the args are NSString objects, and %s would read them as char* — undefined
    // behavior that can crash on device arm64.
    if (error == null) NSLog("%@: %@", tag, message) else NSLog("%@: %@ (%@)", tag, message, error.toString())
}

/** The app's Application Support directory, created if missing (the database and downloads live there). */
@OptIn(ExperimentalForeignApi::class)
internal fun applicationSupportDirectory(): Path {
    val urls = NSFileManager.defaultManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask)
    val base = urls.first() as NSURL
    val directory = (base.path + "/" + NSBundle.mainBundle.bundleIdentifier).toPath()
    NSFileManager.defaultManager.createDirectoryAtPath(
        directory.toString(),
        withIntermediateDirectories = true,
        attributes = null,
        error = null,
    )
    return directory
}
