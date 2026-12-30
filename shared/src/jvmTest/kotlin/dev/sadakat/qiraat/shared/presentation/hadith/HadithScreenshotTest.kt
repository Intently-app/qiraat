package dev.sadakat.qiraat.shared.presentation.hadith

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class HadithScreenshotTest {

    /** From HadeethEnc.com (https://hadeethenc.com/en/browse/hadith/3588), unchanged. */
    private val hadith = Hadith(
        id = 3588,
        title = "The tooth-stick purifies the mouth and pleases the Lord",
        arabic = "عن عائشة رضي الله عنها قالت: قال رسول الله صلى الله عليه وسلم: «السِّوَاكُ مَطْهَرَةٌ " +
            "لِلْفَمِ، مَرْضَاةٌ لِلرَّبِّ».",
        meaning = "‘Ā’ishah (may Allah be pleased with her) reported: The Messenger of Allah (may Allah's " +
            "peace and blessings be upon him) said: \"The tooth-stick purifies the mouth and pleases " +
            "the Lord.\"",
        attribution = "Narrated by An-Nasā’i and Ahmad",
        grade = "Authentic",
        gradeArabic = "صحيح",
        explanation = "The Prophet (may Allah's peace and blessings be upon him) informs us that cleaning our " +
            "teeth with a stick from the Arak tree and the like purifies the mouth from dirt and " +
            "foul smells. Also, it is one of the means for winning Allah's pleasure, for its use " +
            "constitutes obedience to Allah and observance of His command, and it brings about " +
            "cleanliness which Allah Almighty likes.",
        lessons = listOf(
            "This points out the merit of using the tooth stick. The Prophet (may Allah's peace and " +
                "blessings be upon him) encouraged his Ummah to use it often.",
            "When cleaning your teeth with a stick, it is better to use a stick from the Arak tree. " +
                "A toothbrush and toothpaste can be used instead of a stick.",
        ),
    )

    private val topics = listOf(
        HadithTopic(1, "The Noble Qur'an and Qur'anic Sciences", 81, null),
        HadithTopic(3, "The Creed", 471, null),
        HadithTopic(5, "Virtues and Manners", 751, null),
        HadithTopic(7, "Seerah and History", 213, null),
    )

    private val titles = listOf(
        HadithTitle(hadith.id, hadith.title),
        HadithTitle(3017, "When a man loves his brother, he should tell him that he loves him"),
        HadithTitle(8265, "Indeed, the Prophet's character was the Qur’an"),
    )

    private fun home(name: String, night: Boolean, state: HadithUiState) =
        phoneSnapshot(name, night) { HadithScreen(state, HadithActions()) }

    private val front =
        HadithUiState(topics = topics, topicsFetch = Fetch.HERE, today = hadith, todayFetch = Fetch.HERE)

    @Test
    fun frontPageNight() = home("hadith_night", true, front)

    @Test
    fun frontPageDawn() = home("hadith_dawn", false, front)

    @Test
    fun searching() = home(
        "hadith_search_night",
        true,
        front.copy(query = "the", results = titles, searchFetch = Fetch.HERE),
    )

    @Test
    fun nothingFound() = home("hadith_search_nothing_dawn", false, front.copy(query = "xyz", searchFetch = Fetch.HERE))

    @Test
    fun noConnection() = home("hadith_failed_night", true, HadithUiState(topicsFetch = Fetch.FAILED))

    /** The narrowest phone with the largest text: the search's hint takes two lines, and a long title is cut. */
    @Test
    fun largeText() = phoneSnapshot("hadith_large_text_dawn", night = false) {
        val large = Density(LocalDensity.current.density, fontScale = 2f)
        CompositionLocalProvider(LocalDensity provides large) {
            Box(Modifier.width(320.dp)) {
                HadithScreen(front.copy(today = hadith.copy(title = hadith.title.repeat(6))), HadithActions())
            }
        }
    }

    @Test
    fun todayMissing() = home("hadith_today_failed_night", true, front.copy(today = null, todayFetch = Fetch.FAILED))

    @Test
    fun topic() = phoneSnapshot("hadith_topic_night", true) {
        val narrower = listOf(HadithTopic(51, "Virtues", 260, 5), HadithTopic(52, "Manners", 192, 5))
        HadithTopicScreen(
            HadithTopicUiState(HadithLanguage.ENGLISH, "Virtues and Manners", narrower, titles, Fetch.HERE),
            HadithActions(),
        )
    }

    @Test
    fun readerNight() = reader("hadith_reader_night", night = true)

    @Test
    fun readerDawn() = reader("hadith_reader_dawn", night = false)

    private fun reader(name: String, night: Boolean) = phoneSnapshot(name, night) {
        HadithReaderScreen(HadithReaderUiState(hadith, fetch = Fetch.HERE), HadithActions())
    }

    @Test
    fun cardOnHome() = phoneSnapshot("home_hadith_night", true) {
        Box(Modifier.fillMaxSize().padding(Celestial.spacing.gutter)) { HadithCard(onOpen = {}) }
    }

    @Test
    fun `shared, it is whole and says where it is from`() {
        val shared = hadithShareText(hadith, HadithLanguage.BANGLA).split("\n\n")
        assertEquals(hadith.arabic, shared[0])
        assertEquals(hadith.meaning, shared[1])
        assertEquals(
            hadithReferenceText(3588, HadithLanguage.BANGLA) + "\nNarrated by An-Nasā’i and Ahmad · Authentic",
            shared[2],
        )
        assertEquals("https://hadeethenc.com/bn/browse/hadith/3588", shared[3])
    }
}
