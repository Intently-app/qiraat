package dev.sadakat.qiraat.core.data.hadith

import dev.sadakat.qiraat.core.data.translation.HttpText
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class HadeethEncLibraryTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** The publisher: [answer] for each question, which are kept in [asked]. */
    private class Service : HttpText {
        val asked = mutableListOf<String>()
        var answer: (String) -> String = { throw IOException("no network") }

        override suspend fun get(url: String): String {
            asked += url.removePrefix("https://hadeethenc.com/api/v1/")
            return answer(url)
        }
    }

    private val service = Service()
    private var later = 0L

    private fun TestScope.library() = HadeethEncLibrary(
        http = service,
        files = FileSystem.SYSTEM,
        directory = folder.root.toOkioPath() / "hadith",
        now = { System.currentTimeMillis() + later },
        io = StandardTestDispatcher(testScheduler),
    )

    private fun hadith(id: Int = 7, grade: String = "Authentic", hints: String = """[" One. \r",""]""") = """
        {"id":"$id","title":" Title ","hadeeth":"Meaning\n","attribution":"Agreed upon","grade":"$grade",
        "explanation":"","hints":$hints,"translations":["ar"],"hadeeth_ar":"النص","grade_ar":"صحيح"}
    """.trimIndent()

    @Test
    fun `topics know the wider one they belong to`() = runTest {
        service.answer = {
            """[{"id":"5","title":"Virtues","hadeeths_count":"751","parent_id":null},
                {"id":"51","title":"Manners","hadeeths_count":"9","parent_id":"5"}]"""
        }
        val topics = listOf(HadithTopic(5, "Virtues", 751, null), HadithTopic(51, "Manners", 9, 5))
        assertEquals(topics, library().topics(HadithLanguage.BANGLA))
        assertEquals(listOf("categories/list/?language=bn"), service.asked)
    }

    @Test
    fun `a topic comes whole in one answer`() = runTest {
        service.answer = { """{"data":[{"id":"3","title":"A","translations":[]}],"meta":{"last_page":1}}""" }
        assertEquals(listOf(HadithTitle(3, "A")), library().titles(HadithLanguage.ENGLISH, 5))
        assertEquals("hadeeths/list/?language=en&category_id=5&page=1&per_page=5000", service.asked.single())
    }

    @Test
    fun `a hadith is the source's words, without the white space around them`() = runTest {
        service.answer = { hadith() }
        val hadith = library().hadith(HadithLanguage.ENGLISH, 7)!!
        assertEquals("Title", hadith.title)
        assertEquals("Meaning", hadith.meaning)
        assertEquals("النص", hadith.arabic)
        assertEquals(listOf("One."), hadith.lessons)
        assertNull(hadith.explanation)
        assertTrue(hadith.isAuthentic)
        assertEquals("hadeeths/one/?language=en&id=7", service.asked.single())
    }

    @Test
    fun `what was opened opens again without asking, also with no network after a restart`() = runTest {
        service.answer = { hadith() }
        val first = library().hadith(HadithLanguage.ENGLISH, 7)
        service.answer = { throw IOException("no network") }
        assertEquals(first, library().hadith(HadithLanguage.ENGLISH, 7))
        assertEquals(1, service.asked.size)
    }

    @Test
    fun `after two weeks it is asked for again, and what is kept serves when there is no answer`() = runTest {
        service.answer = { hadith() }
        library().hadith(HadithLanguage.ENGLISH, 7)
        later = TimeUnit.DAYS.toMillis(15)
        service.answer = { throw IOException("no network") }
        assertEquals("Meaning", library().hadith(HadithLanguage.ENGLISH, 7)?.meaning)
        service.answer = { hadith().replace("Meaning", "Corrected") }
        assertEquals("Corrected", library().hadith(HadithLanguage.ENGLISH, 7)?.meaning)
        assertEquals(3, service.asked.size)
    }

    @Test
    fun `without a network and with nothing kept there is no hadith`() = runTest {
        assertNull(library().hadith(HadithLanguage.ENGLISH, 7))
        assertNull(library().topics(HadithLanguage.ENGLISH))
    }

    @Test
    fun `another hadith, one without its grade, or no JSON at all is never kept`() = runTest {
        for (wrong in listOf(hadith(id = 8), hadith(grade = " "), "<html>")) {
            service.answer = { wrong }
            assertNull(library().hadith(HadithLanguage.ENGLISH, 7))
        }
        service.answer = { hadith(hints = "null") }
        assertEquals(emptyList<String>(), library().hadith(HadithLanguage.ENGLISH, 7)?.lessons)
        assertThrows(IllegalArgumentException::class.java) { HadeethEncParser.hadith(hadith(id = 8), 7) }
    }

    @Test
    fun `an empty list never takes the place of a good one`() = runTest {
        val topics = """[{"id":"5","title":"Virtues","hadeeths_count":"751","parent_id":null}]"""
        val titles = """{"data":[{"id":"3","title":"A"}]}"""
        service.answer = { if ("categories" in it) topics else titles }
        library().topics(HadithLanguage.ENGLISH)
        library().titles(HadithLanguage.ENGLISH, 5)
        later = TimeUnit.DAYS.toMillis(15)
        service.answer = { if ("categories" in it) "[]" else """{"data":[]}""" }
        assertEquals(listOf(HadithTopic(5, "Virtues", 751, null)), library().topics(HadithLanguage.ENGLISH))
        assertEquals(listOf(HadithTitle(3, "A")), library().titles(HadithLanguage.ENGLISH, 5))
        service.answer = { titles.replace("A", "Corrected") }
        assertEquals(listOf(HadithTitle(3, "Corrected")), library().titles(HadithLanguage.ENGLISH, 5))
    }

    @Test
    fun `a damaged file is asked for again`() = runTest {
        service.answer = { hadith() }
        library().hadith(HadithLanguage.ENGLISH, 7)
        folder.root.walk().single { it.name == "hadith-7.json" }.writeText("{")
        assertEquals("Meaning", library().hadith(HadithLanguage.ENGLISH, 7)?.meaning)
        assertEquals(2, service.asked.size)
    }
}
