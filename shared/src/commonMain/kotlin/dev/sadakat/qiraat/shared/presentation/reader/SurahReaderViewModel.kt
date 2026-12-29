package dev.sadakat.qiraat.shared.presentation.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.ListeningProgress
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.SurahListening
import dev.sadakat.qiraat.core.domain.model.TajweedMark
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.player.WordAudio
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.repository.AudioTimings
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.SurahDownloadState
import dev.sadakat.qiraat.core.domain.repository.SurahDownloads
import dev.sadakat.qiraat.core.domain.repository.TajweedMarks
import dev.sadakat.qiraat.core.domain.repository.WatchConnection
import dev.sadakat.qiraat.core.domain.repository.WordMeanings
import dev.sadakat.qiraat.core.domain.repository.stateOf
import dev.sadakat.qiraat.core.domain.repository.voices
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One-shot result of a "send to watch" request, shown as a snackbar. */
sealed interface ReaderMessage {
    data class SentToWatch(val watches: Int) : ReaderMessage
    data object NoWatch : ReaderMessage
}

/** One word of the glossary with its meaning, or null when none is known for it. */
data class GlossaryWord(val arabic: String, val meaning: String?)

/** The long-pressed ayah: its text, its translation in the current mode, and each word with its meaning. */
data class AyahActionsUi(
    val ayah: Int,
    val arabic: String,
    /** The mode's translation, or English for Arabic only; null if the ayah has none. */
    val translation: String?,
    /** Whose the translation is, where it was chosen; null for the recitation's own. */
    val source: TranslationSource? = null,
    /** Who the translation is by, chosen or the recitation's own; null if the ayah has none. */
    val credit: String? = null,
    /** The translator's notes to it, where the chosen translation has some. */
    val footnotes: String? = null,
    /** Its letters' colours, while tajweed colours are on. */
    val tajweed: List<TajweedMark> = emptyList(),
    val words: List<GlossaryWord>,
)

data class SurahReaderUiState(
    val surah: Surah? = null,
    val ayahs: List<Ayah> = emptyList(),
    val loadFailed: Boolean = false,
    val mode: RecitationMode = RecitationMode.ARABIC_BANGLA,
    val downloadState: SurahDownloadState = SurahDownloadState.NotDownloaded,
    /** The ayah of this surah that is currently playing, if any. */
    val playingAyah: Int? = null,
    /** Ayah to scroll to when the reader opens; 0 = start from the top. */
    val initialAyah: Int = 0,
    /** The ayah the reader was opened at, while it stays there rather than with the recitation; else null. */
    val openedAyah: Int? = null,
    /** Reading comfort prefs: whether translations are drawn and the list mirrors the recitation. */
    val showTranslation: Boolean = true,
    val followAlong: Boolean = true,
    val message: ReaderMessage? = null,
    /** Times each ayah was heard, by ayah - 1; empty until known. */
    val heard: List<Int> = emptyList(),
    /** How far this surah has been listened to; null while nothing of it has been heard. */
    val listening: SurahListening? = null,
    /** Each word's meaning, by ayah, in the word-by-word language; empty while word by word is off. */
    val wordMeanings: Map<Int, List<String>> = emptyMap(),
    /** Where the letters are coloured by tajweed, by ayah; empty while that is off. */
    val tajweed: Map<Int, List<TajweedMark>> = emptyMap(),
    /** The long-pressed ayah's actions (its words with their meanings); null while they are closed. */
    val ayahActions: AyahActionsUi? = null,
    /** The ayahs whose words can be tapped to hear: those the reciter's word times are known for. */
    val sayableAyahs: Set<Int> = emptySet(),
    /** The tapped word being said, if any. */
    val saying: QuranWord? = null,
    /** The surah the recitation has gone on to from this one; null while it hasn't, or once another is chosen. */
    val recitingOn: Surah? = null,
)

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: drop the meanings of a language switched away from.
// One surah brings its text, settings, audio, playback, watch and listening together, and its
// reader its actions: splitting the ViewModel up would only hide that.
@Suppress("LongParameterList", "TooManyFunctions")
class SurahReaderViewModel(
    /** The surah to read. */
    private val surahNumber: Int,
    /** The ayah to open at; 0 is the top. */
    private val initialAyah: Int,
    quranText: QuranText,
    private val settings: QuranSettings,
    private val downloads: SurahDownloads,
    private val player: QuranPlayer,
    private val watch: WatchConnection,
    history: ListeningHistory,
    wordMeanings: WordMeanings,
    tajweedMarks: TajweedMarks,
    private val timings: AudioTimings,
    private val wordAudio: WordAudio,
) : ViewModel() {

    private data class ReaderLoad(
        val surah: Surah? = null,
        val ayahs: List<Ayah> = emptyList(),
        val failed: Boolean = false,
    )

    /** Bumped by [retry] to restart the load. */
    private val retries = MutableStateFlow(0)

    private val load = combine(retries, quranText.editions, ::Pair).flatMapLatest { (retry, _) ->
        flow {
            if (retry > 0) emit(ReaderLoad()) // a retry goes back to loading first
            val surah = quranText.surah(surahNumber)
            emit(ReaderLoad(surah = surah, ayahs = quranText.ayahs(surahNumber)))
        }.catch { emit(ReaderLoad(failed = true)) }
    }

    private val message = MutableStateFlow<ReaderMessage?>(null)

    /** The long-pressed ayah whose actions are open; null while they are closed. */
    private val openAyah = MutableStateFlow<Int?>(null)

    /**
     * The ayah the reader was opened at, kept in view and lit: the player may hold (paused, say) another
     * ayah of this surah. Null once something here is played, or the reader goes back to the recitation.
     */
    private val openedAyah = MutableStateFlow(initialAyah.takeIf { it > 0 })

    private var currentMode: RecitationMode = RecitationMode.ARABIC_BANGLA
    private var currentVoices: Voices = Voices()

    init {
        viewModelScope.launch { settings.mode.collect { currentMode = it } }
        viewModelScope.launch { settings.voices.collect { currentVoices = it } }
        openedAyah.value?.let(::followFrom)
        // The recitation starting again, from anywhere, talks over a word still being said.
        viewModelScope.launch {
            player.nowPlaying.map { it?.isPlaying == true }.distinctUntilChanged().collect { if (it) wordAudio.stop() }
        }
    }

    /** Where the recitation is once it has played on from this surah, on its own, to a later one. */
    private val recitingOn = player.nowPlaying
        .map { it?.surah to (it?.playedOn == true) }
        .distinctUntilChanged()
        .scan(RecitedOn()) { was, (surah, playedOn) ->
            when {
                surah == surahNumber -> RecitedOn(here = true)
                surah != null && playedOn && (was.here || was.surah != null) -> RecitedOn(surah = surah)
                else -> RecitedOn()
            }
        }
        .map { it.surah }
        .distinctUntilChanged()
        .map { number -> number?.let { quranText.surah(it) } }
        // From the start, not only while the reader is on screen: it may turn while the phone is locked.
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The recitation is [here], on this surah, or has gone on from it to [surah]. */
    private data class RecitedOn(val here: Boolean = false, val surah: Int? = null)

    private data class Heard(val perAyah: List<Int>, val listening: SurahListening?)

    /** This surah's listening, per ayah and as a whole. */
    private val heard = history.counts.map { counts ->
        val listening = ListeningProgress.surah(counts, surahNumber)
        Heard(
            (1..QuranMeta.ayahCount(surahNumber)).map {
                counts.count(surahNumber, it)
            },
            listening.takeIf { it.isHeard },
        )
    }

    /** This surah's word meanings in the word-by-word language; empty while it is off or they fail to load. */
    private val meanings = settings.readingPrefs
        .map { it.wordByWord }
        .distinctUntilChanged()
        .flatMapLatest { language ->
            flow { emit(wordMeanings.meanings(surahNumber, language)) }.catch { emit(emptyMap()) }
        }

    /** This surah's tajweed colours; empty while they are off or fail to load. */
    private val tajweed = settings.readingPrefs
        .map { it.tajweed }
        .distinctUntilChanged()
        .flatMapLatest { on ->
            if (on) flow { emit(tajweedMarks.marks(surahNumber)) }.catch { emit(emptyMap()) } else flowOf(emptyMap())
        }

    private data class Reading(
        val mode: RecitationMode,
        val voices: Voices,
        val prefs: ReadingPrefs,
        val meanings: Map<Int, List<String>>,
        val tajweed: Map<Int, List<TajweedMark>>,
    )

    /** The glossary's language: the word-by-word setting's, or English while word by word is off. */
    private val glossaryLanguage = settings.readingPrefs
        .map { prefs -> prefs.wordByWord }
        .distinctUntilChanged()
        .map { wordByWord -> wordByWord.takeIf { it != WordByWord.OFF } ?: WordByWord.ENGLISH }

    /** The open ayah's word meanings, requested only while the actions are open. */
    private val glossaryMeanings = combine(openAyah, glossaryLanguage, ::Pair)
        .flatMapLatest { (ayah, language) ->
            if (ayah == null) {
                flowOf(emptyMap())
            } else {
                flow { emit(wordMeanings.meanings(surahNumber, language)) }.catch { emit(emptyMap()) }
            }
        }

    /** The ayahs with word times in the recitation the mode plays; none if they fail to load. */
    private val sayable = combine(settings.mode, settings.voices) { mode, voices -> mode.tracks(voices).first() }
        .distinctUntilChanged()
        .flatMapLatest { reciter ->
            flow { emit(timings.wordTimings(surahNumber, reciter).keys) }.catch { emit(emptySet()) }
        }

    private data class Actions(
        val openAyah: Int?,
        val mode: RecitationMode,
        val meanings: Map<Int, List<String>>,
        val openedAyah: Int?,
    )

    private val actions = combine(openAyah, settings.mode, glossaryMeanings, openedAyah, ::Actions)

    val uiState: StateFlow<SurahReaderUiState> = combine(
        load,
        combine(settings.mode, settings.voices, settings.readingPrefs, meanings, tajweed, ::Reading),
        combine(downloads.states, heard) { states, heard -> states to heard },
        combine(player.nowPlaying, message, actions) { nowPlaying, message, actions ->
            Triple(nowPlaying, message, actions)
        },
        combine(sayable, wordAudio.saying, recitingOn, ::Triple),
    ) { load, reading, (states, heard), (nowPlaying, message, actions), (sayable, saying, recitingOn) ->
        SurahReaderUiState(
            surah = load.surah,
            ayahs = load.ayahs,
            loadFailed = load.failed,
            mode = reading.mode,
            downloadState = states.stateOf(surahNumber, reading.mode.tracks(reading.voices)),
            playingAyah = nowPlaying?.takeIf { it.surah == surahNumber }?.ayah,
            initialAyah = initialAyah,
            openedAyah = actions.openedAyah,
            showTranslation = reading.prefs.showTranslation,
            followAlong = reading.prefs.followAlong,
            message = message,
            heard = heard.perAyah,
            listening = heard.listening,
            wordMeanings = reading.meanings,
            tajweed = reading.tajweed,
            ayahActions = actionsOf(load, actions)?.let { it.copy(tajweed = reading.tajweed[it.ayah].orEmpty()) },
            sayableAyahs = sayable,
            saying = saying?.takeIf { it.surah == surahNumber },
            recitingOn = recitingOn,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SurahReaderUiState(initialAyah = initialAyah, openedAyah = openedAyah.value),
    )

    /** The word pointer over this surah's reciting ayah; Off while another surah (or nothing) plays. */
    val pointer: StateFlow<WordPointer> = combine(player.nowPlaying, player.pointer) { nowPlaying, pointer ->
        if (nowPlaying?.surah == surahNumber) pointer else WordPointer.Off
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WordPointer.Off)

    /** The long-pressed ayah with each word and its meaning; null while closed or unknown. */
    private fun actionsOf(load: ReaderLoad, actions: Actions): AyahActionsUi? {
        val number = actions.openAyah ?: return null
        val ayah = load.ayahs.getOrNull(number - 1) ?: return null
        val meanings = actions.meanings[number].orEmpty()
        return AyahActionsUi(
            ayah = number,
            arabic = ayah.arabic,
            translation = ayah.meaning(actions.mode),
            source = ayah.chosen?.source,
            credit = ayah.credit(actions.mode.translation ?: Track.ENGLISH),
            footnotes = ayah.chosen?.footnotes,
            words = ArabicWords.ranges(ayah.arabic).mapIndexed { index, range ->
                GlossaryWord(ayah.arabic.substring(range), meanings.getOrNull(index))
            },
        )
    }

    fun playAyah(ayah: Int) {
        player.play(surahNumber, ayah, currentMode)
        followFrom(ayah)
    }

    /** Plays from the basmala when the surah has one, else from verse 1. */
    fun playSurah() {
        val fromAyah = if (QuranMeta.hasBasmalaPrefix(surahNumber)) 0 else 1
        player.play(surahNumber, fromAyah, currentMode)
        followFrom(fromAyah)
    }

    /** Leaves the ayah the reader was opened at for the reciting one. */
    fun followRecitation() {
        openedAyah.value = null
    }

    /** [followRecitation], once the recitation is at [ayah]: until then the player still has its old place. */
    private fun followFrom(ayah: Int) {
        viewModelScope.launch {
            player.nowPlaying.first { it?.surah == surahNumber && it.ayah == ayah }
            followRecitation()
        }
    }

    fun download() {
        downloads.download(surahNumber, currentMode.tracks(currentVoices))
    }

    fun remove() {
        downloads.remove(surahNumber, currentMode.tracks(currentVoices))
    }

    /** Says word [word] (0-based) of [ayah] alone, as the mode's reciter does; a playing recitation pauses for it. */
    fun sayWord(ayah: Int, word: Int) {
        viewModelScope.launch {
            val reciter = currentMode.tracks(currentVoices).first()
            val spanMs = timings.wordTimings(surahNumber, reciter)[ayah]?.spanMs(word) ?: return@launch
            if (player.nowPlaying.value?.isActive == true) player.togglePlayPause()
            val file = QuranAudioUrls.verse(reciter, QuranMeta.globalAyah(surahNumber, ayah))
            wordAudio.say(QuranWord(surahNumber, ayah, word), file, spanMs)
        }
    }

    override fun onCleared() {
        wordAudio.stop()
    }

    /** Repeats [ayah] in the current mode until changed. */
    fun repeatAyah(ayah: Int) {
        player.repeatAyah(surahNumber, ayah, currentMode, times = null)
        followFrom(ayah)
    }

    /** Loads the surah again after a failure. */
    fun retry() {
        retries.value++
    }

    /** Opens the long-pressed [ayah]'s actions, with its words' meanings. */
    fun showAyahActions(ayah: Int) {
        openAyah.value = ayah
    }

    fun dismissAyahActions() {
        openAyah.value = null
    }

    /** Persists [mode]; if this surah is playing, restarts it at the current ayah in the new mode. */
    fun setMode(mode: RecitationMode) {
        viewModelScope.launch {
            settings.setMode(mode)
            player.nowPlaying.value?.let { current ->
                if (current.surah == surahNumber) player.play(surahNumber, current.ayah, mode)
            }
        }
    }

    fun sendToWatch() {
        viewModelScope.launch {
            message.value = if (!watch.isWatchReachable()) {
                ReaderMessage.NoWatch
            } else {
                watch.sendDownload(surahNumber, currentMode.tracks(currentVoices)).fold(
                    onSuccess = { ReaderMessage.SentToWatch(it) },
                    onFailure = { ReaderMessage.NoWatch },
                )
            }
        }
    }

    fun consumeMessage() {
        message.value = null
    }
}
