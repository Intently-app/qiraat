package dev.sadakat.qiraat.core.data.hadith

import android.content.Context
import dev.sadakat.qiraat.core.data.translation.UrlConnectionText
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import kotlinx.coroutines.Dispatchers
import okio.FileSystem
import okio.Path.Companion.toOkioPath

/** The hadith opened on this phone. They can be fetched again, so they stay out of the user's backup. */
fun androidHadithLibrary(context: Context): HadithLibrary = HadeethEncLibrary(
    http = UrlConnectionText,
    files = FileSystem.SYSTEM,
    directory = context.noBackupFilesDir.toOkioPath() / "hadith",
    now = System::currentTimeMillis,
    io = Dispatchers.IO,
)
