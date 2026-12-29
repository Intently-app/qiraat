package dev.sadakat.qiraat.shared.presentation.stories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.player.giveBackAfter
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.core.domain.stories.StoryScene
import dev.sadakat.qiraat.shared.presentation.reels.PassageText
import dev.sadakat.qiraat.shared.presentation.reels.ReelPlayback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a story's screen shows. */
data class StoryUiState(
    val story: Story = Story.YUNUS,
    val current: Int = 0,
    /** How often the current picture was touched. */
    val touched: Int = 0,
    /** Each scene's ayahs, by its place in the story, once loaded. */
    val texts: Map<Int, PassageText> = emptyMap(),
    /** The current scene's recitation, when the player plays it; null otherwise. */
    val playback: ReelPlayback? = null,
    /** Which translation the text shows (the mode's; English when the mode has none), or null for none. */
    val translation: Track? = Track.ENGLISH,
) {
    val scene: StoryScene get() = story.scenes[current]
    val text: PassageText? get() = texts[current]
    val isLast: Boolean get() = current == story.scenes.lastIndex

    /** The picture has a step left to take. */
    val waitsForTouch: Boolean get() = touched < scene.picture.touches

    /** The scene was heard and seen to its end, so the next one may come by itself. */
    val movesOn: Boolean get() = playback?.ended == true && !waitsForTouch && !isLast
}

/**
 * A story, scene by scene: each scene's ayahs are recited as it opens, by the listener's own reciter and in their
 * mode. As Reels does, it plays them on the side, so the listener's place in a surah stays where it was, and
 * leaving gives the player that surah back.
 */
class StoryViewModel(
    private val story: Story,
    private val player: QuranPlayer,
    private val quranText: QuranText,
    private val settings: QuranSettings,
) : ViewModel() {

    private data class Place(val scene: Int = 0, val touched: Int = 0)

    private val place = MutableStateFlow(Place())
    private val texts = MutableStateFlow<Map<Int, PassageText>>(emptyMap())

    /** The passage the story is to play now; null once handed back. */
    private var playing: ReelPassage? = null

    /** The passage the player was last asked for here: [playing] a moment later, once the settings are read. */
    private var askedFor: ReelPassage? = null

    /** Whether the story is on screen. */
    private var visible = false

    init {
        viewModelScope.launch { load() }
    }

    private val playback: Flow<ReelPlayback?> = combine(player.nowPlaying, place) { now, (scene) ->
        val passage = story.scenes[scene].passage
        if (now == null || playing != passage || !passage.contains(now.surah, now.ayah)) {
            null
        } else {
            ReelPlayback(now.ayah, now.isPlaying, now.isBuffering, now.ended)
        }
    }

    private val translation = combine(settings.mode, settings.readingPrefs) { mode, prefs ->
        if (prefs.showTranslation) mode.translation ?: Track.ENGLISH else null
    }

    val uiState: StateFlow<StoryUiState> = combine(place, texts, playback, translation) { place, texts, play, track ->
        StoryUiState(story, place.scene, place.touched, texts, play, track)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StoryUiState(story))

    /** The word being recited, in the current scene only. */
    val pointer: StateFlow<WordPointer> = combine(player.pointer, playback) { pointer, play ->
        if (play == null) WordPointer.Off else pointer
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WordPointer.Off)

    /** How far through the current scene's recitation, 0..1. */
    val progress: StateFlow<Float> = combine(player.progress, playback) { progress, play ->
        if (play == null) 0f else progress.fraction
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0f)

    /** The story came on screen: recite the scene it rests on. */
    fun onShown() {
        visible = true
        play()
    }

    /** It left the screen: stop, and give the player back the listener's own place, paused. */
    fun onHidden() {
        visible = false
        askedFor?.let { player.giveBackAfter(it.surah, it.from..it.to) }
        askedFor = null
        playing = null
    }

    /** Opens scene [index] from its beginning. */
    fun openScene(index: Int) {
        if (index !in story.scenes.indices) return
        place.value = Place(index)
        play()
    }

    /** The picture was touched: it goes a step further, if it has one left. */
    fun touchPicture() = place.update {
        it.copy(touched = (it.touched + 1).coerceAtMost(story.scenes[it.scene].picture.touches))
    }

    /** Pauses or goes on; at the scene's end, recites it again. */
    fun togglePlay() {
        val now = player.nowPlaying.value
        val passage = story.scenes[place.value.scene].passage
        val isOurs = playing == passage && now != null && passage.contains(now.surah, now.ayah)
        if (isOurs && !now.ended) player.togglePlayPause() else play()
    }

    private fun play() {
        if (!visible) return
        val passage = story.scenes[place.value.scene].passage
        playing = passage
        viewModelScope.launch {
            val mode = settings.mode.first()
            // The story may be gone, or at another scene, by now.
            if (playing != passage) return@launch
            askedFor = passage
            player.playPassage(passage.surah, passage.from, passage.to, mode)
        }
    }

    private suspend fun load() {
        for ((index, scene) in story.scenes.withIndex()) {
            val passage = scene.passage
            val text = runCatching {
                val ayahs = quranText.ayahs(passage.surah).filter { it.number in passage.from..passage.to }
                PassageText(quranText.surah(passage.surah), ayahs)
            }.getOrNull() ?: continue
            texts.update { it + (index to text) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
