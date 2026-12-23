package dev.sadakat.qiraat.core.data.translation

import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.repository.PackState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class QuranEncTranslationsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val urdu = TranslationPacks.all.first()

    /** The publisher: [version] of every pack, and [answer] for each surah asked for. */
    private inner class Service : HttpText {
        var version = "1.0.0"
        val asked = mutableListOf<Int>()
        var answer: (Int) -> String = ::surahOf

        override suspend fun get(url: String): String {
            if (url.endsWith("/translations/list")) {
                return """{"translations":[{"key":"${urdu.key}","version":"$version","title":"x"}]}"""
            }
            val surah = url.substringAfterLast('/').toInt()
            assertTrue(url.contains("/${urdu.key}/"))
            asked += surah
            return answer(surah)
        }

        fun surahOf(surah: Int): String = (1..QuranMeta.ayahCount(surah)).joinToString(
            prefix = """{"result":[""",
            postfix = "]}",
        ) { """{"id":"9","sura":"$surah","aya":"$it","translation":"v$version $surah:$it","footnotes":"[1] n"}""" }
    }

    private val service = Service()

    private fun TestScope.translations() = QuranEncTranslations(
        http = service,
        files = FileSystem.SYSTEM,
        directory = folder.root.toOkioPath() / "translations",
        scope = this,
        io = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `a pack comes whole, is read by surah, and is there after a restart`() = runTest {
        val translations = translations()
        assertNull(translations.states.value[urdu.key])
        translations.download(urdu)
        assertEquals(PackState.Downloading(0, 114), translations.states.value[urdu.key])
        advanceUntilIdle()

        assertEquals(PackState.Downloaded("1.0.0"), translations.states.value[urdu.key])
        assertEquals((1..114).toList(), service.asked.sorted())
        val again = translations()
        assertEquals(PackState.Downloaded("1.0.0"), again.states.value[urdu.key])
        val ayahs = again.ayahs(urdu.key, 112)!!
        assertEquals(listOf("v1.0.0 112:1", "[1] n"), ayahs.first().run { listOf(text, footnotes) })
        assertEquals(4, ayahs.size)
    }

    @Test
    fun `a request turned away once is asked again`() = runTest {
        var refusals = 1
        service.answer = { if (it == 50 && refusals-- > 0) throw IOException("503") else service.surahOf(it) }
        val translations = translations()
        translations.download(urdu)
        advanceUntilIdle()

        assertEquals(PackState.Downloaded("1.0.0"), translations.states.value[urdu.key])
    }

    @Test
    fun `a download that stopped goes on where it was`() = runTest {
        service.answer = { if (it > 100) throw IOException("offline") else service.surahOf(it) }
        val translations = translations()
        translations.download(urdu)
        advanceUntilIdle()
        assertEquals(PackState.Failed, translations.states.value[urdu.key])
        assertNull(translations.ayahs(urdu.key, 1))

        service.asked.clear()
        service.answer = service::surahOf
        translations.download(urdu)
        advanceUntilIdle()
        assertEquals(PackState.Downloaded("1.0.0"), translations.states.value[urdu.key])
        assertTrue(service.asked.none { it < 90 })
    }

    @Test
    fun `an incomplete surah is refused, not kept`() = runTest {
        service.answer = { if (it == 2) service.surahOf(1) else service.surahOf(it) }
        val translations = translations()
        translations.download(urdu)
        advanceUntilIdle()

        assertEquals(PackState.Failed, translations.states.value[urdu.key])
    }

    @Test
    fun `a newer version is offered, and the old one is read until it is whole`() = runTest {
        val translations = translations()
        translations.download(urdu)
        advanceUntilIdle()
        service.version = "1.0.1"
        translations.checkForUpdates()
        assertEquals(PackState.Downloaded("1.0.0", hasUpdate = true), translations.states.value[urdu.key])

        service.answer = { throw IOException("offline") }
        translations.download(urdu)
        advanceUntilIdle()
        assertEquals(PackState.Downloaded("1.0.0", hasUpdate = true), translations.states.value[urdu.key])
        assertEquals("v1.0.0 1:1", translations.ayahs(urdu.key, 1)!!.first().text)

        service.answer = service::surahOf
        translations.download(urdu)
        advanceUntilIdle()
        assertEquals(PackState.Downloaded("1.0.1"), translations.states.value[urdu.key])
        assertEquals("v1.0.1 1:1", translations.ayahs(urdu.key, 1)!!.first().text)
        assertEquals(setOf("1.0.1", "version"), folder.root.resolve("translations/${urdu.key}").list()!!.toSet())
    }

    @Test
    fun `a removed pack is gone, also while it is coming`() = runTest {
        val translations = translations()
        translations.download(urdu)
        testScheduler.advanceTimeBy(1)
        translations.remove(urdu)
        advanceUntilIdle()

        assertNull(translations.states.value[urdu.key])
        assertNull(translations().states.value[urdu.key])
    }

    @Test
    fun `a version that names another folder is ignored`() {
        val list = """{"translations":[{"key":"a","version":"../../x"},{"key":"b","version":"1.2"}]}"""
        assertEquals(mapOf("b" to "1.2"), QuranEncParser.versions(list))
        assertThrows(IllegalArgumentException::class.java) { QuranEncParser.versions("<html>") }
    }
}
