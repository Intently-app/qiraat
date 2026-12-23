package dev.sadakat.qiraat.core.domain.translation

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.FakeTranslations
import dev.sadakat.qiraat.core.testing.TestQuran
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslatedQuranTextTest {

    private val urdu = checkNotNull(TranslationPacks.of("urdu_junagarhi"))
    private val source = TranslationSource(urdu, "1.0.0")
    private val translations = FakeTranslations { _, surah ->
        TestQuran.ayahs(surah).map { TranslatedAyah("urdu ${it.number}", source, "a note") }
    }
    private val settings = FakeQuranSettings()
    private val text = TranslatedQuranText(FakeQuranText(), translations, settings)

    @Test
    fun `the chosen translation is read in every mode, with whose it is`() = runTest {
        settings.setTranslation(urdu.key)
        translations.finish(urdu)
        val ayah = text.ayahs(1)[1]
        for (mode in RecitationMode.entries) assertEquals("urdu 2", ayah.meaning(mode))
        assertEquals("beside the Arabic alone, only because it was chosen", "urdu 2", ayah.translation(Track.ARABIC))
        assertEquals("a note", ayah.chosen?.footnotes)
        assertEquals("Muhammad Junagarhi, QuranEnc.com, 1.0.0", ayah.chosen?.source?.credit)
    }

    @Test
    fun `chosen but not on this phone, the app's own text is read, and is nobody else's`() = runTest {
        settings.setTranslation(urdu.key)
        val ayah = text.ayahs(1)[1]
        assertNull(ayah.chosen)
        assertEquals(TestQuran.ayahs(1)[1].bangla, ayah.meaning(RecitationMode.ARABIC_BANGLA))
        assertEquals(TestQuran.ayahs(1)[1].english, ayah.meaning(RecitationMode.ARABIC_ONLY))
    }

    @Test
    fun `none chosen, the app's own text is read`() = runTest {
        translations.finish(urdu)
        assertNull(text.ayahs(1)[1].chosen)
        assertNull(TranslationPacks.of(null))
        assertNull(TranslationPacks.of("no_such_pack"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `it tells when its text changes, and only then`() = runTest {
        val editions = mutableListOf<Any?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { text.editions.toList(editions) }
        settings.setTranslation(urdu.key)
        assertEquals("chosen, but not here: nothing changes", 1, editions.size)
        translations.finish(urdu)
        assertEquals("it came", 2, editions.size)
        translations.finish(urdu)
        assertEquals("the same again", 2, editions.size)
        translations.finish(urdu, version = "1.0.1")
        assertEquals("an update", 3, editions.size)
        settings.setTranslation(null)
        assertEquals("another", 4, editions.size)
    }
}
