package dev.sadakat.qiraat.shared.presentation.home

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runComposeUiTest
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import dev.sadakat.qiraat.shared.presentation.progress.ProgressRowUi
import dev.sadakat.qiraat.shared.presentation.progress.ProgressUiState
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class HomeTabTest {

    @Test
    fun `one surah heard is one surah`() = progressReads("1 min listening · 1 surah heard", surahs = 1)

    @Test
    fun `several surahs heard are surahs`() = progressReads("1 min listening · 2 surahs heard", surahs = 2)

    private fun progressReads(line: String, surahs: Int) = runComposeUiTest {
        val progress = ProgressUiState(
            isLoading = false,
            ayahsHeard = surahs,
            listenedMs = 60_000,
            rows = List(surahs) { ProgressRowUi(it + 1, "Surah", null, 0, 1, 7, 1, 1 / 7f, 1) },
        )
        setContent {
            CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) {
                HomeTab(
                    HomeUiState(isLoading = false),
                    progress,
                    playing = false,
                    actions = HomeTabActions({ _, _ -> }, {}, {}),
                )
            }
        }
        onNodeWithTag("home_list").performScrollToNode(hasText(line))
    }
}
