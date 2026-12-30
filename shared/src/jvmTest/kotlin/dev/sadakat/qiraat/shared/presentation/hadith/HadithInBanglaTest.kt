package dev.sadakat.qiraat.shared.presentation.hadith

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.runComposeUiTest
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.testing.FakeHadithLibrary
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

/** Each screen with what loads it: the numbers follow the language the hadith is read in, all the way. */
@OptIn(ExperimentalTestApi::class)
class HadithInBanglaTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** Of today's candidates only 3017 is authentic, so it is the one shown. */
    private val library = FakeHadithLibrary(ids = listOf(3071, 2753, 5907, 3017)).apply { weaker += listOf(2753, 5907) }
    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_BANGLA)

    @Test
    fun `today's hadith has its numbers in Bangla`() = runComposeUiTest {
        val viewModel = HadithViewModel(library, settings, today = { 0L }, EmptyCoroutineContext)
        shows("সুনান আবু দাউদ") {
            val state by viewModel.uiState.collectAsState()
            HadithScreen(state, HadithActions())
        }
    }

    @Test
    fun `a topic's hadith have their numbers in Bangla`() = runComposeUiTest {
        val viewModel = HadithTopicViewModel(51, library, settings)
        shows("সুনান আবু দাউদ") {
            val state by viewModel.uiState.collectAsState()
            HadithTopicScreen(state, HadithActions())
        }
    }

    private fun ComposeUiTest.shows(collection: String, content: @Composable () -> Unit) {
        setContent { CelestialTheme(night = true, reduceMotion = true, clock = { 0f }, content = content) }
        waitForIdle()
        onNode(hasText("$collection\u00A0৫১২৪", substring = true)).assertExists()
    }
}
