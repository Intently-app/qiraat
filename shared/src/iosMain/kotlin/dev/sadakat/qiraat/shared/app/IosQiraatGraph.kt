package dev.sadakat.qiraat.shared.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.sadakat.qiraat.core.data.IosQuranAssets
import dev.sadakat.qiraat.core.data.audio.AssetAudioTimings
import dev.sadakat.qiraat.core.data.audio.UrlSessionSurahDownloads
import dev.sadakat.qiraat.core.data.hadith.createHadithLibrary
import dev.sadakat.qiraat.core.data.listening.createListeningHistory
import dev.sadakat.qiraat.core.data.listening.createSavedPassages
import dev.sadakat.qiraat.core.data.player.AvQuranPlayer
import dev.sadakat.qiraat.core.data.player.AvWordAudio
import dev.sadakat.qiraat.core.data.settings.createQuranSettings
import dev.sadakat.qiraat.core.data.text.AssetQuranText
import dev.sadakat.qiraat.core.data.text.AssetTafsir
import dev.sadakat.qiraat.core.data.text.AssetTajweedMarks
import dev.sadakat.qiraat.core.data.text.AssetWordMeanings
import dev.sadakat.qiraat.core.data.text.AssetWordRoots
import dev.sadakat.qiraat.core.data.translation.createTranslations
import dev.sadakat.qiraat.core.domain.hadith.SahihHadith
import dev.sadakat.qiraat.core.domain.khatm.KhatmListening
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.WordAudio
import dev.sadakat.qiraat.core.domain.repository.AudioTimings
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.SavedPassages
import dev.sadakat.qiraat.core.domain.repository.SurahDownloads
import dev.sadakat.qiraat.core.domain.repository.Tafsir
import dev.sadakat.qiraat.core.domain.repository.TajweedMarks
import dev.sadakat.qiraat.core.domain.repository.Translations
import dev.sadakat.qiraat.core.domain.repository.WatchConnection
import dev.sadakat.qiraat.core.domain.repository.WordMeanings
import dev.sadakat.qiraat.core.domain.repository.WordRoots
import dev.sadakat.qiraat.core.domain.translation.TranslatedQuranText
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.create
import platform.Foundation.localTimeZone
import platform.Foundation.secondsFromGMT
import platform.Foundation.timeIntervalSince1970
import platform.StoreKit.SKStoreReviewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import kotlin.experimental.ExperimentalNativeApi
import kotlin.math.floor

/**
 * [QiraatGraph] on iOS: one Kotlin object builds the graph, with no DI library crossing the
 * platforms (as on Android, where Hilt provides it). The adapters live in :core:data's iosMain.
 * One per process.
 */
class IosQiraatGraph : QiraatGraph {

    private val assets = IosQuranAssets()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @OptIn(ExperimentalNativeApi::class)
    override val offersStories: Boolean = Platform.isDebugBinary

    @OptIn(ExperimentalNativeApi::class)
    override val hadith: HadithLibrary? = if (Platform.isDebugBinary) SahihHadith(createHadithLibrary()) else null

    override val settings: QuranSettings = createQuranSettings()
    override val translations: Translations = createTranslations(scope)
    override val quranText: QuranText = TranslatedQuranText(AssetQuranText(assets), translations, settings)
    override val history: ListeningHistory = createListeningHistory()
    override val savedPassages: SavedPassages = createSavedPassages()
    override val timings: AudioTimings = AssetAudioTimings(assets)
    override val wordMeanings: WordMeanings = AssetWordMeanings(assets)
    override val tajweedMarks: TajweedMarks = AssetTajweedMarks(assets)
    override val wordRoots: WordRoots = AssetWordRoots(assets)
    override val tafsir: Tafsir = AssetTafsir(assets)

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

    override val wordAudio: WordAudio = AvWordAudio(urlDownloads, scope)

    override val khatmListening = KhatmListening(player, scope)

    /** An iPhone has no watch to talk to (Wear OS is Android-only), so no watch is ever reachable. */
    override val watch: WatchConnection = NoWatchConnection

    override fun now(): Long = (NSDate().timeIntervalSince1970 * MILLIS_PER_SECOND).toLong()

    override fun today(): Long {
        val local = NSDate().timeIntervalSince1970 + NSTimeZone.localTimeZone.secondsFromGMT
        return floor(local / SECONDS_PER_DAY).toLong()
    }

    private object NoWatchConnection : WatchConnection {
        override suspend fun isWatchReachable(): Boolean = false

        override suspend fun sendDownload(surah: Int, tracks: List<Track>): Result<Int> =
            Result.failure(UnsupportedOperationException("No watch is linked on iOS"))
    }

    private companion object {
        private const val MILLIS_PER_SECOND = 1_000L
        private const val SECONDS_PER_DAY = 86_400.0
    }
}

/**
 * [QiraatPlatform] on iOS: the version from the bundle, the share sheet over whatever view is
 * showing. No notification ask: nothing is ever posted.
 */
class IosQiraatPlatform : QiraatPlatform {

    override val versionName: String =
        NSBundle.mainBundle.infoDictionary?.get("CFBundleShortVersionString") as? String ?: "0"

    /** A screen that is night whatever the theme is open. */
    var barsForNight by mutableStateOf(false)
        private set

    override fun keepBarsForNight(on: Boolean) {
        barsForNight = on
    }

    /** Qira'at's watch app is Wear OS only, so an iPhone has none to send to. */
    override val hasWatchApp: Boolean = false

    override fun shareText(text: String) {
        val root = rootView()
        val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        root?.presentViewController(sheet, animated = true, completion = null)
    }

    /** The picture as a UIImage, the text beside it, in the system share sheet. */
    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    override fun shareImage(png: ByteArray, text: String) {
        val data = png.usePinned { pinned -> NSData.create(bytes = pinned.addressOf(0), length = png.size.toULong()) }
        val image = UIImage.imageWithData(data) ?: return shareText(text)
        val sheet = UIActivityViewController(activityItems = listOf(image, text), applicationActivities = null)
        rootView()?.presentViewController(sheet, animated = true, completion = null)
    }

    // No askForNotifications: the iOS app posts no notifications (the lock screen and Control Center
    // controls need no permission), so it asks for none.

    /** The App Store's own dialog, over the scene in front; iOS shows it at most three times a year. */
    override fun askForRating() {
        val scene = UIApplication.sharedApplication.connectedScenes
            .filterIsInstance<UIWindowScene>()
            .firstOrNull { it.activationState == UISceneActivationStateForegroundActive } ?: return
        SKStoreReviewController.requestReviewInScene(scene)
    }

    /** Gives every window [style], so the status bar suits the theme rather than the phone's setting. */
    fun applyInterfaceStyle(style: UIUserInterfaceStyle) {
        UIApplication.sharedApplication.windows.forEach { (it as? UIWindow)?.overrideUserInterfaceStyle = style }
    }

    /** The view the share sheet comes up over: the key window's root, on a scene or (the old way) not. */
    private fun rootView(): UIViewController? {
        val application = UIApplication.sharedApplication
        val window = application.keyWindow
            ?: application.windows.firstOrNull { (it as? UIWindow)?.keyWindow == true } as? UIWindow
        return window?.rootViewController
    }
}
