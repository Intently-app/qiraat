package dev.sadakat.qiraat.widget

import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetUpdaterTest {

    private val drawn = mutableListOf<String>()
    private val redraw = object : WidgetRedraw {
        override suspend fun continueListening() = add("continue")
        override suspend fun ayahOfTheDay() = add("ayah")
        override suspend fun progress() = add("progress")
        private fun add(name: String) {
            drawn += name
        }
    }

    @Test
    fun `each widget is drawn again when what it shows changes, and all of them with the theme`() = runTest {
        val player = FakeQuranPlayer()
        val settings = FakeQuranSettings()
        val history = FakeListeningHistory()
        var today = 20_000L
        val states = WidgetStates(player, settings, history, FakeQuranText()) { today }
        fun drawnNow(): Set<String> {
            advanceTimeBy(WidgetStates.DAY_CHECK_MS + 1_000)
            return drawn.toSet().also { drawn.clear() }
        }
        WidgetUpdater(states, redraw).start(backgroundScope)
        assertEquals(setOf("continue", "ayah", "progress"), drawnNow())
        assertEquals(emptySet<String>(), drawnNow())

        player.play(2, 5, RecitationMode.ARABIC_ONLY)
        assertEquals(setOf("continue"), drawnNow())
        history.recordHeard(AyahRef(2, 5), 1)
        assertEquals(setOf("progress"), drawnNow())
        today++
        assertEquals(setOf("ayah"), drawnNow())
        settings.updateReadingPrefs { it.copy(themeMode = ThemeMode.DARK) }
        assertEquals(setOf("continue", "ayah", "progress"), drawnNow())
    }
}
