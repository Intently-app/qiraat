package dev.sadakat.qandeel.core.data.audio

import dev.sadakat.qandeel.core.data.applicationSupportDirectory
import dev.sadakat.qandeel.core.data.logInfo
import dev.sadakat.qandeel.core.domain.audio.DownloadAggregation
import dev.sadakat.qandeel.core.domain.audio.FileDownloadState
import dev.sadakat.qandeel.core.domain.audio.QuranAudioUrls
import dev.sadakat.qandeel.core.domain.model.QuranMeta
import dev.sadakat.qandeel.core.domain.model.Track
import dev.sadakat.qandeel.core.domain.repository.SurahDownloadState
import dev.sadakat.qandeel.core.domain.repository.SurahDownloads
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSBundle
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLErrorCancelled
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDownloadDelegateProtocol
import platform.Foundation.NSURLSessionDownloadTask
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSURLSessionTaskDelegateProtocol
import platform.darwin.NSObject

/**
 * [SurahDownloads] on a background URLSession, mirroring
 * [dev.sadakat.qandeel.core.data.audio.MediaSurahDownloads]: one download task per verse file,
 * files under Application Support (`quran_audio/`, excluded from iCloud backup), and the per-surah
 * states derived by [DownloadAggregation].
 *
 * The session is a background session (`backgroundSessionConfigurationWithIdentifier`), so iOS
 * keeps downloading while the app lives on (the audio background mode keeps the process alive
 * during playback) and across relaunches. What is deliberately not wired is the AppDelegate hook
 * `application(_:handleEventsForBackgroundURLSession:completionHandler:)`: on a relaunch the
 * session reconnects and finishes its files, but the system cannot snapshot the app when it is
 * done (it logs an assertion instead).
 */
@OptIn(ExperimentalForeignApi::class)
class UrlSessionSurahDownloads(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) : SurahDownloads {

    private val directory: String = (applicationSupportDirectory() / "quran_audio").toString()

    /** Download state by file id; absent = untracked (never requested, or removed). */
    private val fileStates = HashMap<String, FileDownloadState>()

    /** The running task of each file id that has one. */
    private val tasks = HashMap<String, NSURLSessionDownloadTask>()

    private val _states = MutableStateFlow<Map<Int, Map<Track, SurahDownloadState>>>(emptyMap())
    override val states: StateFlow<Map<Int, Map<Track, SurahDownloadState>>> = _states.asStateFlow()

    private val delegate = Delegate()

    private val session: NSURLSession = NSURLSession.sessionWithConfiguration(
        NSURLSessionConfiguration.backgroundSessionConfigurationWithIdentifier(
            NSBundle.mainBundle.bundleIdentifier + ".downloads",
        ),
        delegate,
        null,
    )

    init {
        val manager = NSFileManager.defaultManager
        manager.createDirectoryAtPath(directory, withIntermediateDirectories = true, attributes = null, error = null)
        excludeFromBackup(directory)
        // What is on disk is downloaded; a pair with some files but not all reads as Failed until
        // it is downloaded again (downloading retries), as with Media3's persisted index.
        // Everything below runs on [scope] (the main dispatcher), which serializes it with the
        // delegate's events and download/remove: no further locking is needed.
        scope.launch {
            val present = withContext(Dispatchers.Default) {
                manager.contentsOfDirectoryAtPath(directory, null)
                    ?.filterIsInstance<NSString>().orEmpty()
                    .map { fileIdOf(it.toString()) }
            }
            for (id in present) fileStates[id] = FileDownloadState.COMPLETED
            recompute(allPairs())
        }
    }

    override fun download(surah: Int, tracks: List<Track>) {
        val files = tracks.flatMap { track -> QuranAudioUrls.surahFiles(surah, track) }
        scope.launch {
            val toStart = files.filter { file ->
                NSURL.URLWithString(file.url) != null &&
                    fileStates[file.id] != FileDownloadState.COMPLETED &&
                    tasks[file.id] == null
            }
            val started = toStart.mapNotNull { file ->
                // The delegate reads the download id back off the task (see Delegate.idOf).
                val task = session.downloadTaskWithURL(NSURL.URLWithString(file.url)!!)
                task.taskDescription = file.id
                tasks[file.id] = task
                fileStates[file.id] = FileDownloadState.ACTIVE
                task
            }
            recompute(tracks.map { surah to it })
            started.forEach(NSURLSessionDownloadTask::resume)
        }
    }

    override fun remove(surah: Int, tracks: List<Track>) {
        val removing = tracks.mapTo(hashSetOf()) { surah to it }
        val tracked = _states.value
        val doomed = tracks
            .flatMap { track -> QuranAudioUrls.surahFiles(surah, track) }
            .filterNot { file ->
                // The shared basmala ("ar/1"/"en/1") outlives a surah while any other tracked pair
                // still needs it. Per-surah files ("bn/intro/…", verses) always go.
                val sharers = DownloadAggregation.pairsContaining(file.id)
                sharers.size > 1 &&
                    sharers.any { pair ->
                        pair !in removing && tracked[pair.first]?.containsKey(pair.second) == true
                    }
            }
        scope.launch {
            for (file in doomed) {
                tasks.remove(file.id)?.cancel()
                fileStates.remove(file.id)
                NSFileManager.defaultManager.removeItemAtPath(pathOfFile(file.id), error = null)
            }
            recompute(tracks.map { surah to it })
        }
    }

    /**
     * The URL of [fileId]'s downloaded file, if it is on disk: the player plays it offline instead
     * of streaming it (the counterpart of Android's cache data source).
     */
    fun localFileUrl(fileId: String): NSURL? {
        val path = pathOfFile(fileId)
        return if (NSFileManager.defaultManager.fileExistsAtPath(path)) NSURL.fileURLWithPath(path) else null
    }

    /**
     * Recomputes the pairs' states from the current file states. Runs on [scope] (the main
     * dispatcher), serialized with the delegate's events and with download/remove.
     */
    private fun recompute(pairs: Collection<Pair<Int, Track>>) {
        if (pairs.isEmpty()) return
        val snapshot = fileStates.toMap()
        _states.update { current ->
            val next = HashMap(current)
            for ((surah, track) in pairs) {
                val state = DownloadAggregation.stateOf(surah, track, snapshot)
                val inner = next[surah]?.toMutableMap() ?: mutableMapOf()
                if (state == null) inner.remove(track) else inner[track] = state
                if (inner.isEmpty()) next.remove(surah) else next[surah] = inner
            }
            next
        }
    }

    /** A file's name is its download id with the slashes flattened ("ar/255" → "ar_255.mp3"). */
    private fun pathOfFile(fileId: String): String = "$directory/${fileId.replace('/', '_')}.mp3"

    private fun fileIdOf(fileName: String): String = fileName.removeSuffix(".mp3").replace('_', '/')

    /** Downloads are device-only cache, not the user's iCloud data. */
    private fun excludeFromBackup(path: String) {
        NSURL.fileURLWithPath(path).setResourceValue(true, NSURLIsExcludedFromBackupKey, null)
    }

    /** The session's delegate: file completion and task failure, delivered on a session queue. */
    private inner class Delegate :
        NSObject(),
        NSURLSessionDownloadDelegateProtocol,
        NSURLSessionTaskDelegateProtocol {

        override fun URLSession(
            session: NSURLSession,
            downloadTask: NSURLSessionDownloadTask,
            didFinishDownloadingToURL: NSURL,
        ) {
            val id = idOf(downloadTask) ?: return
            val source = didFinishDownloadingToURL.path ?: return
            val destination = pathOfFile(id)
            // The system deletes the source when this returns; a failed landing is a failed file.
            val landed = run {
                NSFileManager.defaultManager.removeItemAtPath(destination, error = null)
                val moved = NSFileManager.defaultManager.copyItemAtPath(source, destination, error = null)
                if (moved) excludeFromBackup(destination)
                moved
            }
            if (!landed) logInfo(TAG, "Could not land the download of $id")
            scope.launch {
                tasks.remove(id)
                if (landed) fileStates[id] = FileDownloadState.COMPLETED else fileStates[id] = FileDownloadState.FAILED
                recompute(DownloadAggregation.pairsContaining(id))
            }
        }

        override fun URLSession(session: NSURLSession, task: NSURLSessionTask, didCompleteWithError: NSError?) {
            val id = idOf(task) ?: return
            if (didCompleteWithError == null) return // didFinishDownloadingToURL owns the success.
            val cancelled = didCompleteWithError.code == NSURLErrorCancelled.toLong()
            scope.launch {
                tasks.remove(id)
                when {
                    cancelled -> fileStates.remove(id)

                    // A remove() in flight: not a failure.

                    else -> fileStates[id] = FileDownloadState.FAILED
                }
                recompute(DownloadAggregation.pairsContaining(id))
            }
        }

        /** The download id this task was created with (download wrote it on the task). */
        private fun idOf(task: NSURLSessionTask): String? = task.taskDescription
    }

    private fun allPairs(): List<Pair<Int, Track>> = buildList {
        for (surah in 1..QuranMeta.SURAH_COUNT) {
            for (track in Track.entries) add(surah to track)
        }
    }

    private companion object {
        private const val TAG = "UrlSessionDownloads"
    }
}
