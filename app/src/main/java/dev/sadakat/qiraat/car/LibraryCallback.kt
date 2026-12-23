package dev.sadakat.qiraat.car

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ControllerInfo
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import dev.sadakat.qiraat.core.data.player.ExoQuranPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.guava.future

/**
 * Answers what a car, an assistant or the system asks of the session: the lists of [library], and what to
 * play for an item, spoken words or a bare "play". The items it gives are [player]'s own queue.
 */
@OptIn(UnstableApi::class)
class LibraryCallback(
    private val library: ListeningLibrary,
    private val player: ExoQuranPlayer,
    private val scope: CoroutineScope,
) : MediaLibrarySession.Callback {

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> = scope.future { LibraryResult.ofItem(library.root, params) }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
        library.item(mediaId, session.maySeePersonal(browser))?.let { LibraryResult.ofItem(it, null) }
            ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
    }

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
        library.children(parentId, session.maySeePersonal(browser))?.let { pageOf(it, page, pageSize, params) }
            ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
    }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        query: String,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> = scope.future {
        session.notifySearchResultChanged(browser, query, library.search(query).size, params)
        LibraryResult.ofVoid()
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        scope.future { pageOf(library.search(query), page, pageSize, params) }

    /** One item, or spoken words, is a whole surah's queue. */
    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: ControllerInfo,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaItemsWithStartPosition> = scope.future {
        val asked = mediaItems.getOrNull(startIndex.coerceAtLeast(0))
        val spoken = asked?.requestMetadata?.searchQuery
        val start = if (spoken != null) library.startOfSpoken(spoken) else asked?.let { library.startOf(it.mediaId) }
        queueFrom(start)
    }

    /** "Play" with nothing queued: from a car, headphones, or the system's own controls after a restart. */
    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: ControllerInfo,
        isForPlayback: Boolean,
    ): ListenableFuture<MediaItemsWithStartPosition> = scope.future { queueFrom(library.continueStart()) }

    private suspend fun queueFrom(start: Start?): MediaItemsWithStartPosition {
        val (surah, ayah, mode) = start ?: throw UnsupportedOperationException("Nothing to play")
        val queue = player.queueFor(surah, ayah, mode)
        return MediaItemsWithStartPosition(queue.items, queue.startIndex, C.TIME_UNSET)
    }

    /** What was heard and downloaded is for the car and the system (and this app), not for any app that asks. */
    private fun MediaSession.maySeePersonal(browser: ControllerInfo): Boolean = browser.isTrusted ||
        // These two go by the package's name alone.
        (browser.isPackageNameVerified && (isAutoCompanionController(browser) || isAutomotiveController(browser)))

    private fun pageOf(
        items: List<MediaItem>,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): LibraryResult<ImmutableList<MediaItem>> {
        val from = (page.toLong() * pageSize).coerceIn(0L, items.size.toLong()).toInt()
        val to = (from.toLong() + pageSize).coerceIn(from.toLong(), items.size.toLong()).toInt()
        return LibraryResult.ofItemList(items.subList(from, to), params)
    }
}
