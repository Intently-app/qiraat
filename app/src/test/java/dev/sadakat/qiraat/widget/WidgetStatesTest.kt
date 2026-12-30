package dev.sadakat.qiraat.widget

import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.core.domain.reels.AyahOfTheDay
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.TestQuran
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStatesTest {

    private val player = FakeQuranPlayer()
    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_ENGLISH)
    private val history = FakeListeningHistory()
    private val today = 20_000L

    private val states = WidgetStates(player, settings, history, FakeQuranText()) { today }

    @Test
    fun `it continues what plays, else where it was last`() = runTest {
        assertNull(states.continueListening.first())

        settings.saveLastPosition(LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY))
        assertEquals(
            ContinueState("Al-Baqara", AyahRef(2, 255), 286, isPlaying = false),
            states.continueListening.first(),
        )

        // From the basmala, which belongs to the first ayah.
        player.play(2, fromAyah = 0, mode = RecitationMode.ARABIC_ONLY)
        assertEquals(ContinueState("Al-Baqara", AyahRef(2, 1), 286, isPlaying = true), states.continueListening.first())
        player.togglePlayPause()
        assertEquals(false, states.continueListening.first()?.isPlaying)
    }

    @Test
    fun `the day's ayah comes in the mode's language, English for Arabic only`() = runTest {
        val ref = AyahOfTheDay.of(today)
        val ayah = TestQuran.ayahs(ref.surah)[ref.ayah - 1]

        assertEquals(ref, states.ayahOfTheDay.first().ref)
        assertEquals(ayah.english, states.ayahOfTheDay.first().translation)
        assertEquals("Saheeh International", states.ayahOfTheDay.first().translator)
        settings.setMode(RecitationMode.ARABIC_BANGLA)
        assertEquals(ayah.bangla, states.ayahOfTheDay.first().translation)
        assertEquals("Muhiuddin Khan", states.ayahOfTheDay.first().translator)
        settings.setMode(RecitationMode.ARABIC_ONLY)
        assertEquals(ayah.english, states.ayahOfTheDay.first().translation)
    }

    @Test
    fun `a chosen translation keeps the credit its publisher asks for in its text`() = runTest {
        val source = TranslationSource(TranslationPacks.all.first(), "1.0.0")
        val text = FakeQuranText { surah ->
            TestQuran.ayahs(surah).map { it.copy(chosen = TranslatedAyah("Chosen ${it.number}", source)) }
        }
        val state = WidgetStates(player, settings, history, text) { today }.ayahOfTheDay.first()
        assertEquals("Chosen ${state.ref.ayah}\n(${source.credit})", state.translation)
        assertNull(state.translator)
    }

    @Test
    fun `progress is the share of the Quran's ayahs heard`() = runTest {
        for (ayah in 1..7) history.recordHeard(AyahRef(1, ayah), atMs = 1)
        val progress = states.progress.first()
        assertEquals(7, progress.ayahsHeard)
        assertTrue(progress.coverage in 0.001f..0.0012f)
    }
}
