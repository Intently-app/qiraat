package dev.sadakat.qiraat.core.data.hadith

import dev.sadakat.qiraat.core.data.translation.UrlSessionText
import dev.sadakat.qiraat.core.data.translation.fetchedDirectory
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import okio.FileSystem
import okio.SYSTEM
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

private const val MS_PER_SECOND = 1000

/** The hadith opened on this phone. */
fun createHadithLibrary(): HadithLibrary = HadeethEncLibrary(
    http = UrlSessionText,
    files = FileSystem.SYSTEM,
    directory = fetchedDirectory("hadith"),
    now = { (NSDate().timeIntervalSince1970 * MS_PER_SECOND).toLong() },
    io = Dispatchers.IO,
)
