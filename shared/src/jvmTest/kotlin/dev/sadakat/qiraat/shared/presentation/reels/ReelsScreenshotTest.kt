package dev.sadakat.qiraat.shared.presentation.reels

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.Revelation
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import dev.sadakat.qiraat.shared.presentation.main.MainTab
import dev.sadakat.qiraat.shared.presentation.main.MainTabs
import dev.sadakat.qiraat.shared.presentation.main.MiniPlayerActions
import org.junit.Test

/** Reels in the tabs' frame (no mini player: Reels is its own player), its pause, the share card and Saved. */
class ReelsScreenshotTest {

    private val ikhlas = Surah(112, "سُورَةُ ٱلْإِخْلَاصِ", "Al-Ikhlaas", "Sincerity", 4, Revelation.MECCAN)

    private val ayahs = listOf(
        Ayah(112, 1, 6222, "قُلْ هُوَ ٱللَّهُ أَحَدٌ", "Say, \"He is Allah, [who is] One,", "বলুন, তিনি আল্লাহ, এক,"),
        Ayah(112, 2, 6223, "ٱللَّهُ ٱلصَّمَدُ", "Allah, the Eternal Refuge.", "আল্লাহ অমুখাপেক্ষী,"),
        Ayah(
            112,
            3,
            6224,
            "لَمْ يَلِدْ وَلَمْ يُولَدْ",
            "He neither begets nor is born,",
            "তিনি কাউকে জন্ম দেননি এবং কেউ তাকে জন্ম দেয়নি",
        ),
        Ayah(
            112,
            4,
            6225,
            "وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ",
            "Nor is there to Him any equivalent.\"",
            "এবং তার সমতুল্য কেউ নেই।",
        ),
    )

    private val passage = ReelPassage(112, 1, 4, 1f)
    private val text = PassageText(ikhlas, ayahs)

    private val state = ReelsUiState(
        pages = listOf(ReelPage.Passage(passage, text), ReelPage.Passage(ReelPassage(1, 1, 5), null)),
        current = 0,
        playback = ReelPlayback(ayah = 2, isPlaying = true, isBuffering = false, ended = false),
        translation = Track.ENGLISH,
        saved = setOf(passage.id),
    )

    private fun reels(
        name: String,
        state: ReelsUiState,
        night: Boolean = true,
        pointer: WordPointer = WordPointer.Reciting(1),
    ) = phoneSnapshot("reels_$name", night, reduceMotion = true) {
        MainTabs(MainTab.REELS, onSelect = {
        }, player = null, playerActions = MiniPlayerActions({}, {}, {})) { _, padding ->
            ReelsScreen(state, pointer, progress = { 0.45f }, actions = ReelsActions(), contentPadding = padding)
        }
    }

    @Test
    fun playing() = reels("night", state)

    @Test
    fun playingDawn() = reels("dawn", state, night = false)

    @Test
    fun beforePlaybackWithTheHint() =
        reels("first", state.copy(playback = null, saved = emptySet(), showHint = true), pointer = WordPointer.Off)

    @Test
    fun aPause() = reels("pause", state.copy(pages = listOf(ReelPage.Pause(reflected = 10)), playback = null))

    @Test
    fun theShareCard() = phoneSnapshot("reels_share_card", night = true, reduceMotion = true) {
        ShareCard(passage, text, Track.ENGLISH, Modifier.fillMaxSize())
    }

    @Test
    fun saved() = phoneSnapshot("saved_night", night = true, reduceMotion = true) {
        Box(Modifier.fillMaxSize()) {
            SavedScreen(
                SavedUiState(
                    listOf(
                        SavedRowUi(passage, "Al-Ikhlaas", ayahs.first().arabic),
                        SavedRowUi(
                            ReelPassage(2, 255, 257),
                            "Al-Baqara",
                            "ٱللَّهُ لَآ إِلَٰهَ إِلَّا هُوَ ٱلْحَىُّ ٱلْقَيُّومُ",
                        ),
                    ),
                ),
                SavedActions(),
            )
        }
    }
}
