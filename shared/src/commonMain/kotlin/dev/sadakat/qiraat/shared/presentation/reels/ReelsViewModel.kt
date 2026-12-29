package dev.sadakat.qiraat.shared.presentation.reels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.player.giveBackAfter
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.core.domain.reels.ReelPassages
import dev.sadakat.qiraat.core.domain.reels.ReelQueue
import dev.sadakat.qiraat.core.domain.reels.ReelShuffle
import dev.sadakat.qiraat.core.domain.repository.ListeningCounts
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.SavedPassages
import dev.sadakat.qiraat.core.domain.repository.WordMeanings
import dev.sadakat.qiraat.core.domain.repository.voices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** A passage's text, loaded as its page comes near: the surah, the ayahs and (word by word) their words' meanings. */
data class PassageText(
    val surah: Surah,
    val ayahs: List<Ayah>,
    /** Each ayah's words' meanings, by ayah number, while word by word is on; else empty. */
    val meanings: Map<Int, List<String>> = emptyMap(),
)

/** One page of the feed. */
sealed interface ReelPage {

    /** A passage to listen to; [text] is null until loaded (or if it couldn't be). */
    data class Passage(val passage: ReelPassage, val text: PassageText? = null) : ReelPage

    /** A pause between passages, after [reflected] of them this session. */
    data class Pause(val reflected: Int) : ReelPage
}

/** What plays on the current page: its ayah, and whether it plays, waits, or has ended. */
data class ReelPlayback(val ayah: Int, val isPlaying: Boolean, val isBuffering: Boolean, val ended: Boolean)

/** What Reels shows. */
data class ReelsUiState(
    val pages: List<ReelPage> = emptyList(),
    /** The page the feed rests on. */
    val current: Int = 0,
    /** The current passage's playback, when the player plays it; null otherwise. */
    val playback: ReelPlayback? = null,
    val mode: RecitationMode = RecitationMode.ARABIC_BANGLA,
    val voices: Voices = Voices(),
    /** Which translation the text shows (the mode's; English when the mode has none), or null for none. */
    val translation: Track? = Track.ENGLISH,
    val wordByWord: Boolean = false,
    /** Ids of the saved passages. */
    val saved: Set<String> = emptySet(),
    val loop: Boolean = false,
    /** Whether to show the "swipe up" hint: until the user's first swipe. */
    val showHint: Boolean = false,
) {
    val currentPage: ReelPage? get() = pages.getOrNull(current)

    fun isSaved(passage: ReelPassage): Boolean = passage.id in saved
}

/**
 * Reels: a calm vertical feed of short, complete passages of the Quran, shuffled without repeats
 * ([ReelShuffle]) and each recited as it comes to rest. When a passage ends the screen moves on
 * after a short rest (unless Loop is on); every [PAUSE_EVERY] passages a pause page offers to stop.
 *
 * Reels plays passages on the side ([QuranPlayer.playPassage] without remembering them), so the
 * user's own place in a surah stays where it was; leaving Reels puts that surah back in the player.
 */
// The feed brings the player, the text, the settings, what was heard and what was saved together:
// splitting the ViewModel up would only hide that.
@Suppress("LongParameterList", "TooManyFunctions")
class ReelsViewModel(
    private val player: QuranPlayer,
    private val quranText: QuranText,
    private val settings: QuranSettings,
    private val history: ListeningHistory,
    private val savedPassages: SavedPassages,
    private val wordMeanings: WordMeanings,
    private val now: () -> Long,
    private val random: Random = Random.Default,
) : ViewModel() {

    private val pages = MutableStateFlow<List<ReelPage>>(emptyList())
    private val current = MutableStateFlow(0)

    /** The queue position of the feed's first passage, and the queue itself. */
    private var queue: ReelQueue? = null
    private var firstPosition = 0

    /** The passage Reels is to play now; null once handed back. */
    private var playingPassage: ReelPassage? = null

    /** The passage the player was last asked for here: [playingPassage] a moment later, once the settings are read. */
    private var askedFor: ReelPassage? = null

    /** Whether the feed is on screen (the tab is open and the app in front). */
    private var visible = false

    init {
        viewModelScope.launch { start() }
        // Another translation: what was loaded is read again, the page on screen first.
        viewModelScope.launch {
            quranText.editions.distinctUntilChanged().drop(1).collect { reloadText() }
        }
    }

    private val playback: Flow<ReelPlayback?> = combine(player.nowPlaying, current, pages) { playing, index, list ->
        val passage = (list.getOrNull(index) as? ReelPage.Passage)?.passage
        if (playing == null || passage == null || !isOurs(playing, passage)) {
            null
        } else {
            ReelPlayback(playing.ayah, playing.isPlaying, playing.isBuffering, playing.ended)
        }
    }

    private val reading = combine(settings.mode, settings.voices, settings.readingPrefs) { mode, voices, prefs ->
        Reading(mode, voices, prefs.showTranslation, prefs.wordByWord)
    }

    private data class Reading(
        val mode: RecitationMode,
        val voices: Voices,
        val showTranslation: Boolean,
        val wordByWord: WordByWord,
    )

    private val extras = combine(
        savedPassages.saved.map { list -> list.mapTo(HashSet()) { it.passage.id } },
        settings.reelsPrefs,
    ) { saved, prefs -> saved to prefs }

    val uiState: StateFlow<ReelsUiState> = combine(pages, current, playback, reading, extras) {
            list,
            index,
            play,
            read,
            (saved, prefs),
        ->
        ReelsUiState(
            pages = list,
            current = index,
            playback = play,
            mode = read.mode,
            voices = read.voices,
            translation = if (read.showTranslation) read.mode.translation ?: Track.ENGLISH else null,
            wordByWord = read.wordByWord != WordByWord.OFF,
            saved = saved,
            loop = prefs.loop,
            showHint = !prefs.hintSeen,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ReelsUiState())

    /** The word being recited, for the current passage only (another surah's pointer means nothing here). */
    val pointer: StateFlow<WordPointer> = combine(player.pointer, playback) { pointer, play ->
        if (play == null) WordPointer.Off else pointer
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WordPointer.Off)

    /** How far through the current passage, 0..1 (the player's queue is the passage). */
    val progress: StateFlow<Float> = combine(player.progress, playback) { progress: PlaybackProgress, play ->
        if (play == null) 0f else progress.fraction
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0f)

    /** Reels came on screen: play the page it rests on. */
    fun onShown() {
        visible = true
        playCurrent()
    }

    /**
     * Reels left the screen (another tab, the app in the background, another screen): stop the
     * passage and give the player back the user's own place, paused.
     */
    fun onHidden() {
        visible = false
        giveBack()
    }

    private fun giveBack() {
        askedFor?.let { player.giveBackAfter(it.surah, it.from..it.to) }
        askedFor = null
        playingPassage = null
    }

    /** The feed came to rest on [page]. */
    fun onSettled(page: Int) {
        if (page !in pages.value.indices) return
        val moved = page != current.value
        if (moved) {
            current.value = page
            viewModelScope.launch { settings.updateReelsPrefs { it.copy(hintSeen = true) } }
        }
        val list = pages.value
        if (page >= list.size - LOOK_AHEAD) extendPages()
        loadTextAround(page)
        savePosition(page)
        playCurrent(resume = moved)
    }

    /** Tap on the passage: pause or resume; at its end, hear it again. */
    fun togglePlay() {
        val passage = currentPassage() ?: return
        val playing = player.nowPlaying.value
        if (playing == null || !isOurs(playing, passage) || playing.ended) {
            play(passage)
        } else {
            player.togglePlayPause()
        }
    }

    fun toggleSave(passage: ReelPassage) {
        viewModelScope.launch {
            if (passage.id in uiState.value.saved) {
                savedPassages.remove(passage)
            } else {
                savedPassages.save(passage, now())
            }
        }
    }

    /** Loop: the current passage again and again instead of moving on. */
    fun toggleLoop() {
        val loop = !uiState.value.loop
        viewModelScope.launch { settings.updateReelsPrefs { it.copy(loop = loop) } }
        val passage = currentPassage() ?: return
        val playing = player.nowPlaying.value ?: return
        if (isOurs(playing, passage)) player.setRepeat(repeatFor(passage, loop))
    }

    /**
     * Hands the passage's surah to the player from the passage's first ayah, remembered as the
     * user's place: listening goes on beyond Reels.
     */
    fun listenToSurah(passage: ReelPassage) {
        playingPassage = null
        askedFor = null
        viewModelScope.launch { player.play(passage.surah, passage.from, settings.mode.first()) }
    }

    /** What the current page's surah is, to read in context: its passage. */
    fun currentPassage(): ReelPassage? = (pages.value.getOrNull(current.value) as? ReelPage.Passage)?.passage

    private suspend fun start() {
        val passages = ReelPassages.all
        val stored = settings.reelQueue.first()?.takeIf { it.fits(passages) && it.position < passages.size }
        val heard = history.counts.first()
        val start = stored ?: ReelQueue(ReelShuffle.shuffle(passages, isHeard(heard), random))
        queue = start
        firstPosition = start.position
        pages.value = buildPages(from = 0, count = INITIAL_PAGES)
        loadTextAround(0)
        if (stored == null) settings.saveReelQueue(start)
        playCurrent()
    }

    private fun isHeard(counts: ListeningCounts): (ReelPassage) -> Boolean =
        { passage -> passage.globalAyahs.any { counts.count(it) > 0 } }

    /**
     * Pages for passages [from]..[from] + [count] of the session, with a pause page after every
     * [PAUSE_EVERY]. Past the round's end the queue moves on to a new round.
     */
    private fun buildPages(from: Int, count: Int): List<ReelPage> = buildList {
        for (n in from until from + count) {
            val passage = passageAt(n) ?: break
            add(ReelPage.Passage(passage))
            val reflected = n + 1
            if (reflected % PAUSE_EVERY == 0) add(ReelPage.Pause(reflected))
        }
    }

    /**
     * The session's [n]th passage (0 = the first shown). The session's order is the stored round,
     * then as many fresh rounds as the user goes through, one after another.
     */
    private fun passageAt(n: Int): ReelPassage? {
        val passages = ReelPassages.all
        var q = queue ?: return null
        val position = firstPosition + n
        while (position >= q.order.size) {
            val next = ReelShuffle.nextRound(q, passages, { false }, random)
            q = q.copy(order = q.order + next.order)
        }
        queue = q
        return passages[q.order[position]]
    }

    private fun extendPages() {
        val passagesSoFar = pages.value.count { it is ReelPage.Passage }
        pages.update { it + buildPages(from = passagesSoFar, count = LOAD_MORE) }
    }

    /** Loads the text of the passages on and around [page], keeping what was loaded. */
    private fun loadTextAround(page: Int) {
        val list = pages.value
        for (index in page - TEXT_AROUND..page + TEXT_AROUND) {
            val entry = list.getOrNull(index) as? ReelPage.Passage
            if (entry != null && entry.text == null) loadText(index, entry)
        }
    }

    private fun reloadText() {
        pages.update { list -> list.map { if (it is ReelPage.Passage) it.copy(text = null) else it } }
        loadTextAround(current.value)
    }

    private fun loadText(index: Int, entry: ReelPage.Passage) {
        viewModelScope.launch {
            val text = runCatching { textOf(entry.passage) }.getOrNull() ?: return@launch
            pages.update { pages ->
                pages.mapIndexed { i, p -> if (i == index && p == entry) entry.copy(text = text) else p }
            }
        }
    }

    private suspend fun textOf(passage: ReelPassage): PassageText {
        val surah = quranText.surah(passage.surah)
        val ayahs = quranText.ayahs(passage.surah).filter { it.number in passage.from..passage.to }
        val language = settings.readingPrefs.first().wordByWord
        val meanings = if (language == WordByWord.OFF) {
            emptyMap()
        } else {
            runCatching { wordMeanings.meanings(passage.surah, language) }.getOrDefault(emptyMap())
                .filterKeys { it in passage.from..passage.to }
        }
        return PassageText(surah, ayahs, meanings)
    }

    /** Remembers where the feed is, so Reels opens there next time: that round, at that passage. */
    private fun savePosition(page: Int) {
        val q = queue ?: return
        val size = ReelPassages.all.size
        val passagesBefore = pages.value.take(page + 1).count { it is ReelPage.Passage } - 1
        val position = firstPosition + passagesBefore.coerceAtLeast(0)
        val round = position / size
        val stored = ReelQueue(q.order.drop(round * size).take(size), position % size, q.round + round)
        viewModelScope.launch { settings.saveReelQueue(stored) }
    }

    /**
     * Plays the current page's passage, unless the player has it already. One that waits there paused or ended is
     * only played on with [resume]: the feed has come back to it, from a pause page. A pause page pauses.
     */
    private fun playCurrent(resume: Boolean = false) {
        if (!visible) return
        when (val page = pages.value.getOrNull(current.value)) {
            is ReelPage.Passage -> {
                val playing = player.nowPlaying.value
                when {
                    playing == null || !isOurs(playing, page.passage) -> play(page.passage)
                    !resume || playing.isActive -> Unit
                    playing.ended -> play(page.passage)
                    else -> player.togglePlayPause()
                }
            }

            is ReelPage.Pause -> rest()

            null -> Unit
        }
    }

    /** Quiet on a pause page: what plays pauses there, and what is still on its way doesn't begin. */
    private fun rest() {
        val ours = askedFor
        playingPassage = ours
        if (ours == null || !player.holdsPassage(ours.surah, ours.from..ours.to)) return
        val playing = player.nowPlaying.value
        when {
            playing == null || !isOurs(playing, ours) -> giveBack()
            playing.isActive -> player.togglePlayPause()
        }
    }

    private fun play(passage: ReelPassage) {
        playingPassage = passage
        viewModelScope.launch {
            val loop = settings.reelsPrefs.first().loop
            val mode = settings.mode.first()
            // Reels may be gone, or on another page, by now.
            if (playingPassage != passage) return@launch
            askedFor = passage
            player.playPassage(passage.surah, passage.from, passage.to, mode, loop = loop)
        }
    }

    /** Whether what [playing] plays is [passage], started by Reels. */
    private fun isOurs(playing: NowPlaying, passage: ReelPassage): Boolean =
        playingPassage == passage && playing.surah == passage.surah && playing.ayah in passage.from..passage.to

    private fun repeatFor(passage: ReelPassage, loop: Boolean): RepeatSetting =
        if (loop) RepeatSetting.Range(passage.from, passage.to, null) else RepeatSetting.Off

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val PAUSE_EVERY = 10
        const val INITIAL_PAGES = 12
        const val LOAD_MORE = 10
        const val LOOK_AHEAD = 4
        const val TEXT_AROUND = 2
    }
}
