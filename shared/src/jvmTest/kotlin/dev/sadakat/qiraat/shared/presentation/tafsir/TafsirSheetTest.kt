package dev.sadakat.qiraat.shared.presentation.tafsir

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import dev.sadakat.qiraat.core.domain.repository.TafsirLanguage
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class TafsirSheetTest {

    @Test
    fun `the next explanation opens at its top`() = runComposeUiTest {
        var ayah by mutableIntStateOf(282)
        setContent {
            CelestialTheme(night = true, reduceMotion = true) {
                TafsirSheet(
                    TafsirUi(2, "Al-Baqarah", ayah, ayah, "Ayah $ayah", TafsirLanguage.ENGLISH, LONG),
                    onLanguageChange = {},
                    onPrevious = {},
                    onNext = { ayah++ },
                    onDismiss = {},
                )
            }
        }
        onNodeWithText("Next").performScrollTo()
        assertTrue(scrolled() > 0f)

        onNodeWithText("Next").performClick()

        onNodeWithText("Ayah 283").assertExists()
        assertEquals(0f, scrolled())
    }

    private fun ComposeUiTest.scrolled(): Float =
        onNode(hasScrollAction()).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    private companion object {
        val LONG = "What it means. ".repeat(600)
    }
}
