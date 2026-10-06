package dev.sadakat.qandeel.shared.app

import dev.sadakat.qandeel.core.data.IosQuranAssets
import dev.sadakat.qandeel.core.data.audio.AssetAudioTimings
import dev.sadakat.qandeel.core.data.audio.UrlSessionSurahDownloads
import dev.sadakat.qandeel.core.data.listening.createListeningHistory
import dev.sadakat.qandeel.core.data.player.AvQuranPlayer
import dev.sadakat.qandeel.core.data.settings.createQuranSettings
import dev.sadakat.qandeel.core.data.text.AssetQuranText
import dev.sadakat.qandeel.core.data.text.AssetWordMeanings
import dev.sadakat.qandeel.core.domain.model.Track
import dev.sadakat.qandeel.core.domain.player.QuranPlayer
import dev.sadakat.qandeel.core.domain.repository.AudioTimings
import dev.sadakat.qandeel.core.domain.repository.ListeningHistory
import dev.sadakat.qandeel.core.domain.repository.QuranSettings
import dev.sadakat.qandeel.core.domain.repository.QuranText
import dev.sadakat.qandeel.core.domain.repository.SurahDownloads
import dev.sadakat.qandeel.core.domain.repository.WatchConnection
import dev.sadakat.qandeel.core.domain.repository.WordMeanings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter

/**
 * [QandeelGraph] on iOS: one Kotlin object builds the graph, with no DI library crossing the
 * platforms (as on Android, where Hilt provides it). The adapters live in :core:data's iosMain.
 * One per process.
 */
class IosQandeelGraph : QandeelGraph {

    private val assets = IosQuranAssets()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override val quranText: QuranText = AssetQuranText(assets)
    override val settings: QuranSettings = createQuranSettings()
    override val history: ListeningHistory = createListeningHistory()
    override val timings: AudioTimings = AssetAudioTimings(assets)
    override val wordMeanings: WordMeanings = AssetWordMeanings(assets)

    private val urlDownloads = UrlSessionSurahDownloads(scope)
    override val downloads: SurahDownloads = urlDownloads

    override val player: QuranPlayer = AvQuranPlayer(
        quranText = quranText,
        settings = settings,
        timings = timings,
        history = history,
        downloads = urlDownloads,
        scope = scope,
    )

    /** An iPhone has no watch to talk to (Wear OS is Android-only), so no watch is ever reachable. */
    override val watch: WatchConnection = NoWatchConnection

    override fun now(): Long = (NSDate().timeIntervalSince1970 * MILLIS_PER_SECOND).toLong()

    private object NoWatchConnection : WatchConnection {
        override suspend fun isWatchReachable(): Boolean = false

        override suspend fun sendDownload(surah: Int, tracks: List<Track>): Result<Int> =
            Result.failure(UnsupportedOperationException("No watch is linked on iOS"))
    }

    private companion object {
        private const val MILLIS_PER_SECOND = 1_000L
    }
}

/**
 * [QandeelPlatform] on iOS: the version from the bundle, the share sheet over whatever view is
 * showing, and the notification ask through UserNotifications.
 */
class IosQandeelPlatform : QandeelPlatform {

    override val versionName: String =
        NSBundle.mainBundle.infoDictionary?.get("CFBundleShortVersionString") as? String ?: "0"

    override fun shareText(text: String) {
        val root = rootView()
        val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        root?.presentViewController(sheet, animated = true, completion = null)
    }

    override fun askForNotifications() {
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
        ) { _, _ -> }
    }

    /** The view the share sheet comes up over: the key window's root, on a scene or (the old way) not. */
    private fun rootView(): UIViewController? {
        val application = UIApplication.sharedApplication
        val window = application.keyWindow
            ?: application.windows.firstOrNull { (it as? UIWindow)?.keyWindow == true } as? UIWindow
        return window?.rootViewController
    }
}
