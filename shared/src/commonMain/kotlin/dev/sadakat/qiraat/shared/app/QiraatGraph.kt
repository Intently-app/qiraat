package dev.sadakat.qiraat.shared.app

import dev.sadakat.qiraat.core.domain.khatm.KhatmListening
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.Speakers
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
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.CoroutineContext

/**
 * The domain ports the shared UI's ViewModels are built from, one implementation per platform:
 * on Android Hilt provides them, on iOS a Kotlin object does. No DI library crosses platforms.
 */
interface QiraatGraph {
    val quranText: QuranText
    val settings: QuranSettings

    /** The translations to read, downloaded or not. */
    val translations: Translations
    val downloads: SurahDownloads
    val player: QuranPlayer

    /** Speakers and TVs to play on; null where the app can't. */
    val speakers: Speakers? get() = null

    /**
     * Whether the prophets' stories are offered. In test builds only: no story is released before a person with the
     * knowledge has approved it (issue 195).
     */
    val offersStories: Boolean get() = false

    /**
     * The hadith; null where the section isn't offered. In test builds only, until the owner has decided on it and it
     * is reviewed (issue 198).
     */
    val hadith: HadithLibrary? get() = null

    /** Says a single tapped word. */
    val wordAudio: WordAudio

    /** Plays a Khatm plan's day, one surah after the other. */
    val khatmListening: KhatmListening
    val history: ListeningHistory
    val savedPassages: SavedPassages
    val timings: AudioTimings
    val wordMeanings: WordMeanings
    val tajweedMarks: TajweedMarks
    val wordRoots: WordRoots
    val tafsir: Tafsir
    val watch: WatchConnection

    /** Epoch milliseconds now. */
    fun now(): Long

    /** Today where the phone is, as days since 1970. */
    fun today(): Long

    /** Where a ViewModel does what is too long for a frame; tests keep it on their own thread. */
    val background: CoroutineContext get() = Dispatchers.Default
}

/** What only the platform can do for the shared UI. */
interface QiraatPlatform {
    /** The app's version, for About. */
    val versionName: String

    /** Opens the platform's share sheet with [text]. */
    fun shareText(text: String)

    /**
     * Opens the platform's share sheet with an image ([png], a PNG file's bytes) and [text] beside it
     * (where the receiving app takes both). Platforms that can't share images share the text.
     */
    fun shareImage(png: ByteArray, text: String) = shareText(text)

    /** Asks to show notifications (playback controls, download progress), where that needs asking. */
    fun askForNotifications() {}

    /**
     * Asks for a store rating through the store's own dialog. The store decides whether it shows and says
     * nothing about it, so nothing may depend on it.
     */
    fun askForRating() {}

    /** While [on], the system's bars suit a night screen, whatever the theme. */
    fun keepBarsForNight(on: Boolean) {}

    /**
     * Whether Qira'at has a watch app here (Wear OS, on Android). Where it hasn't (iOS), the UI offers no
     * "send to watch" and names no other platform, as App Review requires (guideline 2.3.10).
     */
    val hasWatchApp: Boolean get() = true
}
