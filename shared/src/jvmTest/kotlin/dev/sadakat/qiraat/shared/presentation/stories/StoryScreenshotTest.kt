package dev.sadakat.qiraat.shared.presentation.stories

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import dev.sadakat.qiraat.core.domain.model.ArabicTextSize
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.Revelation
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import dev.sadakat.qiraat.shared.designsystem.captureGolden
import dev.sadakat.qiraat.shared.designsystem.onSmallPhone
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import dev.sadakat.qiraat.shared.presentation.components.ClearOf
import dev.sadakat.qiraat.shared.presentation.reels.PassageText
import dev.sadakat.qiraat.shared.presentation.reels.ReelPlayback
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every scene of Yunus's story as its recitation ends, and the pictures that change by touch on the way. */
@OptIn(ExperimentalTestApi::class)
class StoryScreenshotTest {

    private val surahs = listOf(
        Surah(21, "سُورَةُ الأَنبِيَاءِ", "Al-Anbiyaa", "The Prophets", 112, Revelation.MECCAN),
        Surah(37, "سُورَةُ الصَّافَّاتِ", "As-Saaffaat", "Those drawn up in Ranks", 182, Revelation.MECCAN),
    ).associateBy { it.number }

    private val ayahs = AYAHS.trim().lines().map { line ->
        val parts = line.split('|')
        Ayah(parts[0].toInt(), parts[1].toInt(), parts[2].toInt(), arabic = parts[3], english = parts[4], bangla = "")
    }

    private val texts = Story.YUNUS.scenes.withIndex().associate { (index, scene) ->
        val passage = scene.passage
        index to PassageText(
            surahs.getValue(passage.surah),
            ayahs.filter { it.surah == passage.surah && it.number in passage.from..passage.to },
        )
    }

    private fun state(index: Int, touched: Int = 0) = StoryUiState(
        current = index,
        touched = touched,
        texts = texts,
        playback = reciting(Story.YUNUS.scenes[index].passage.from),
        translation = Track.ENGLISH,
    )

    private fun reciting(ayah: Int) = ReelPlayback(ayah, isPlaying = true, isBuffering = false, ended = false)

    private fun scene(index: Int, touched: Int = 0, name: String = "") =
        phoneSnapshot(golden(index, name), night = true, reduceMotion = true) { Scene(state(index, touched)) }

    private fun sceneOnASmallPhone(index: Int, touched: Int = 0) =
        onSmallPhone(night = true, content = { Scene(state(index, touched)) }) {
            onRoot().captureGolden(golden(index, "_small"))
        }

    private fun golden(index: Int, name: String) =
        "story_yunus_${index + 1}_${Story.YUNUS.scenes[index].picture.name.lowercase()}$name"

    @Composable
    private fun Scene(state: StoryUiState, pointer: WordPointer = WordPointer.Reciting(1)) =
        StoryScreen(state, pointer, progress = { 0.4f }, actions = StoryActions())

    @Test
    fun cardOnHomeDawn() = card("home_story_dawn", night = false)

    @Test
    fun cardOnHomeNight() = card("home_story_night", night = true)

    private fun card(name: String, night: Boolean) = phoneSnapshot(name, night, reduceMotion = true) {
        Box(Modifier.fillMaxSize().padding(Celestial.spacing.gutter)) { StoryCard(Story.YUNUS, onOpen = {}) }
    }

    @Test
    fun shore() = scene(0)

    @Test
    fun ship() = scene(1)

    @Test
    fun storm() = scene(2)

    @Test
    fun deep() = scene(3)

    @Test
    fun darkBeforeATouch() = scene(4)

    @Test
    fun darkHalfway() = scene(4, touched = 2, name = "_half")

    @Test
    fun darkWithTheLight() = scene(4, touched = 3, name = "_done")

    @Test
    fun rise() = scene(5)

    @Test
    fun vineBeforeATouch() = scene(6)

    @Test
    fun vineGrown() = scene(6, touched = 3, name = "_done")

    @Test
    fun townBeforeATouch() = scene(7)

    @Test
    fun townLit() = scene(7, touched = 4, name = "_done")

    @Test
    fun darkOnASmallPhone() = sceneOnASmallPhone(4)

    @Test
    fun vineOnASmallPhone() = sceneOnASmallPhone(6, touched = 1)

    /** Nothing stands below the Arabic here, and the small meem under its last word is whole. */
    @Test
    fun deepInArabicOnly() = phoneSnapshot(golden(3, "_arabic"), night = true, reduceMotion = true) {
        Scene(state(3).copy(translation = null))
    }

    /** The last line at its largest on a small phone, scrolled to: its marks are whole here too. */
    @Test
    fun townInLargeArabicOnlyOnASmallPhone() {
        val state = state(7).copy(translation = null, playback = reciting(148))
        val content = @Composable {
            CelestialTheme(night = true, reduceMotion = true, arabicScale = ArabicTextSize.XXLARGE.scale, clock = {
                0f
            }) {
                Scene(state, WordPointer.Reciting(3))
            }
        }
        onSmallPhone(night = true, content = content) { onRoot().captureGolden(golden(7, "_small_large_arabic")) }
    }

    /** The second ayah while it is recited: its line stands clear of the faded edge, marks and all. */
    @Test
    fun secondAyahOnASmallPhone() {
        val state = state(6, touched = 1).copy(playback = reciting(146))
        onSmallPhone(night = true, content = { Scene(state) }) {
            onRoot().captureGolden(golden(6, "_small_second"))
        }
    }

    @Test
    fun `what is recited is brought clear of the faded edges, and from its beginning when it is too tall`() {
        val clear = ClearOf(edge = 36f, marks = 10f)
        val place = 200f
        assertEquals("in the middle it stays", 0f, clear.calculateScrollDistance(60f, 50f, place), 0f)
        assertEquals("in the lower edge", 36f, clear.calculateScrollDistance(140f, 50f, place), 0f)
        assertEquals("only its marks in it", 6f, clear.calculateScrollDistance(110f, 50f, place), 0f)
        assertEquals("in the upper edge", -26f, clear.calculateScrollDistance(10f, 50f, place), 0f)
        assertEquals("too tall", 24f, clear.calculateScrollDistance(60f, 180f, place), 0f)
    }

    @Test
    fun `on a small phone the text follows the recitation, and then the meaning read aloud`() {
        var state by mutableStateOf(state(6))
        var pointer by mutableStateOf<WordPointer>(WordPointer.Reciting(0))
        onSmallPhone(night = true, content = { Scene(state, pointer) }) {
            val first = onNodeWithText("But We threw him onto the open shore while he was ill.")
            val second = onNodeWithText("And We caused to grow over him a gourd vine.")
            first.assertIsDisplayed()
            second.assertIsNotDisplayed()

            state = state.copy(playback = reciting(146))
            pointer = WordPointer.Translating
            second.assertIsDisplayed()

            state = state(7)
            pointer = WordPointer.Reciting(0)
            onNodeWithText("And We sent him to [his people of] a hundred thousand or more.").assertIsDisplayed()
        }
    }
}

/** The story's ayahs as the app has them: surah, ayah, global number, Arabic and the English meaning. */
private const val AYAHS = """
37|139|3927|وَإِنَّ يُونُسَ لَمِنَ ٱلْمُرْسَلِينَ|And indeed, Jonah was among the messengers.
37|140|3928|إِذْ أَبَقَ إِلَى ٱلْفُلْكِ ٱلْمَشْحُونِ|[Mention] when he ran away to the laden ship.
37|141|3929|فَسَاهَمَ فَكَانَ مِنَ ٱلْمُدْحَضِينَ|And he drew lots and was among the losers.
37|142|3930|فَٱلْتَقَمَهُ ٱلْحُوتُ وَهُوَ مُلِيمٌۭ|Then the fish swallowed him, while he was blameworthy.
21|87|2570|وَذَا ٱلنُّونِ إِذ ذَّهَبَ مُغَٰضِبًۭا فَظَنَّ أَن لَّن نَّقْدِرَ عَلَيْهِ فَنَادَىٰ فِى ٱلظُّلُمَٰتِ أَن لَّآ إِلَٰهَ إِلَّآ أَنتَ سُبْحَٰنَكَ إِنِّى كُنتُ مِنَ ٱلظَّٰلِمِينَ|And [mention] the man of the fish, when he went off in anger and thought that We would not decree [anything] upon him. And he called out within the darknesses, "There is no deity except You; exalted are You. Indeed, I have been of the wrongdoers."
21|88|2571|فَٱسْتَجَبْنَا لَهُۥ وَنَجَّيْنَٰهُ مِنَ ٱلْغَمِّ ۚ وَكَذَٰلِكَ نُۨجِى ٱلْمُؤْمِنِينَ|So We responded to him and saved him from the distress. And thus do We save the believers.
37|145|3933|۞ فَنَبَذْنَٰهُ بِٱلْعَرَآءِ وَهُوَ سَقِيمٌۭ|But We threw him onto the open shore while he was ill.
37|146|3934|وَأَنۢبَتْنَا عَلَيْهِ شَجَرَةًۭ مِّن يَقْطِينٍۢ|And We caused to grow over him a gourd vine.
37|147|3935|وَأَرْسَلْنَٰهُ إِلَىٰ مِا۟ئَةِ أَلْفٍ أَوْ يَزِيدُونَ|And We sent him to [his people of] a hundred thousand or more.
37|148|3936|فَـَٔامَنُوا۟ فَمَتَّعْنَٰهُمْ إِلَىٰ حِينٍۢ|And they believed, so We gave them enjoyment [of life] for a time.
"""
