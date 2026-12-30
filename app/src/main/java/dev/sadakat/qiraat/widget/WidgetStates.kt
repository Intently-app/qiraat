package dev.sadakat.qiraat.widget

import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.ListeningProgress
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.reels.AyahOfTheDay
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** What the continue listening widget shows: where the recitation is, or was. */
data class ContinueState(val surah: String, val ref: AyahRef, val ayahCount: Int, val isPlaying: Boolean)

/**
 * What the ayah of the day widget shows; [translation] is in the language of the mode, or the one chosen, with the name
 * its publisher asks for. [translator] is who a built-in one is by, for where there is room.
 */
data class AyahState(
    val ref: AyahRef,
    val surah: String,
    val arabic: String,
    val translation: String,
    val translator: String? = null,
)

/** What the progress widget shows. */
data class ProgressState(val ayahsHeard: Int, val coverage: Float)

/** What the widgets show, from the same ports as the app's screens. */
@Singleton
class WidgetStates(
    private val player: QuranPlayer,
    private val settings: QuranSettings,
    private val history: ListeningHistory,
    private val quranText: QuranText,
    private val today: () -> Long,
) {
    @Inject
    constructor(player: QuranPlayer, settings: QuranSettings, history: ListeningHistory, quranText: QuranText) :
        this(player, settings, history, quranText, { LocalDate.now().toEpochDay() })

    /** The theme the app is set to; the phone's own where it follows that. */
    val theme: Flow<ThemeMode> = settings.readingPrefs.map { it.themeMode }.distinctUntilChanged()

    private data class Place(val ref: AyahRef, val isPlaying: Boolean)

    /** What plays, else where it was last; null before anything has played. */
    val continueListening: Flow<ContinueState?> =
        combine(player.nowPlaying, settings.lastPosition) { playing, last ->
            // The basmala is ayah 0: it is shown as the ayah it opens.
            playing?.let { Place(AyahRef(it.surah, it.ayah.coerceAtLeast(1)), it.isPlaying || it.isBuffering) }
                ?: last?.let { Place(AyahRef(it.ref.surah, it.ref.ayah.coerceAtLeast(1)), isPlaying = false) }
        }.distinctUntilChanged().map { place ->
            place?.let {
                val surah = quranText.surah(it.ref.surah)
                ContinueState(surah.nameEnglish, it.ref, surah.ayahCount, it.isPlaying)
            }
        }

    private val day: Flow<Long> = flow {
        while (true) {
            emit(today())
            delay(DAY_CHECK_MS)
        }
    }.distinctUntilChanged()

    val ayahOfTheDay: Flow<AyahState> = combine(
        day,
        settings.mode.map { it.translation ?: Track.ENGLISH }.distinctUntilChanged(),
        quranText.editions,
    ) { day, language, _ -> ayahOf(day, language) }

    private suspend fun ayahOf(day: Long, language: Track): AyahState {
        val ref = AyahOfTheDay.of(day)
        val ayah = quranText.ayahs(ref.surah)[ref.ayah - 1]
        val surah = quranText.surah(ref.surah).nameEnglish
        val translation = ayah.translation(language).orEmpty()
        val credit = ayah.credit(language)
        return if (ayah.chosen != null) {
            AyahState(ref, surah, ayah.arabic, "$translation\n($credit)")
        } else {
            AyahState(ref, surah, ayah.arabic, translation, credit)
        }
    }

    val progress: Flow<ProgressState> = history.counts.map { counts ->
        ListeningProgress.quran(counts).let { ProgressState(it.ayahsHeard, it.coverage) }
    }.distinctUntilChanged()

    internal companion object {
        const val DAY_CHECK_MS = 60_000L
    }
}
