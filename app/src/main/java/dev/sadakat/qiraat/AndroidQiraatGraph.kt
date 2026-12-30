package dev.sadakat.qiraat

import dev.sadakat.qiraat.cast.Casting
import dev.sadakat.qiraat.core.domain.hadith.SahihHadith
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
import dev.sadakat.qiraat.shared.app.QiraatGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.LocalDate
import java.util.Optional
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/** The shared UI's ports on the phone: what Hilt provides, handed over as one graph. */
@Singleton
class AndroidQiraatGraph @Inject constructor(
    override val quranText: QuranText,
    override val settings: QuranSettings,
    override val translations: Translations,
    override val downloads: SurahDownloads,
    override val player: QuranPlayer,
    override val wordAudio: WordAudio,
    override val history: ListeningHistory,
    override val savedPassages: SavedPassages,
    override val timings: AudioTimings,
    override val wordMeanings: WordMeanings,
    override val tajweedMarks: TajweedMarks,
    override val wordRoots: WordRoots,
    override val tafsir: Tafsir,
    override val watch: WatchConnection,
    casting: Optional<Casting>,
    hadithLibrary: Provider<HadithLibrary>,
) : QiraatGraph {
    override val speakers: Speakers? = casting.map { it.speakers }.orElse(null)

    override val offersStories: Boolean = BuildConfig.DEBUG

    override val hadith: HadithLibrary? = if (BuildConfig.DEBUG) SahihHadith(hadithLibrary.get()) else null

    override val khatmListening = KhatmListening(player, CoroutineScope(SupervisorJob() + Dispatchers.Main))

    override fun now(): Long = System.currentTimeMillis()

    override fun today(): Long = LocalDate.now().toEpochDay()
}
