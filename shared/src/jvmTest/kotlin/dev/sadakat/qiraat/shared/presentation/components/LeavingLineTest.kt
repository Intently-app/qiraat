package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class LeavingLineTest {

    /** The first words of 2:255 on a few lines, and how tall the letters are with the marks above them. */
    private fun onLines(check: (layout: TextLayoutResult, tall: Float) -> Unit) = runDesktopComposeUiTest {
        lateinit var layout: TextLayoutResult
        var em = 0f
        setContent {
            CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) {
                val style = Celestial.quran.display
                em = style.fontSize.value
                layout = rememberTextMeasurer().measure(
                    "ٱللَّهُ لَآ إِلَٰهَ إِلَّا هُوَ ٱلْحَىُّ ٱلْقَيُّومُ ۚ لَا تَأْخُذُهُۥ سِنَةٌۭ وَلَا نَوْمٌۭ",
                    style,
                    constraints = Constraints(maxWidth = 260),
                    density = Density(1f),
                )
            }
        }
        waitForIdle()
        assertTrue("only ${layout.lineCount} lines", layout.lineCount >= 3)
        check(layout, PILL_ASCENT_EM * em)
    }

    /** The ink of each line, in order. */
    private fun TextLayoutResult.inks(cut: Float, recited: Int? = null): List<Float> {
        val leaving = leavingLine(this, cut, recited)
        return List(lineCount) { Color.White.leaving(getLineStart(it), leaving).alpha }
    }

    @Test
    fun `a line whose marks are cut off is gone, and at most one is on its way`() = onLines { layout, tall ->
        for (cut in -100..layout.size.height + 100) {
            val inks = layout.inks(cut.toFloat())
            inks.forEachIndexed { line, ink ->
                val marks = layout.getLineBaseline(line) - tall
                if (marks <= cut) assertEquals("line $line, cut at $cut", 0f, ink, 0f)
            }
            assertTrue("$inks, cut at $cut", inks.count { it > 0f && it < 1f } <= 1)
            assertEquals("the upper lines leave first, cut at $cut", inks.sorted(), inks)
        }
        assertEquals(List(layout.lineCount) { 1f }, layout.inks(cut = -100f))
        assertEquals(List(layout.lineCount) { 0f }, layout.inks(cut = layout.size.height + 100f))
    }

    @Test
    fun `the line being recited never fades`() = onLines { layout, _ ->
        for (line in 0 until layout.lineCount) {
            for (cut in 0..layout.size.height step 5) {
                val inks = layout.inks(cut.toFloat(), recited = layout.getLineStart(line))
                assertEquals("line $line, cut at $cut", 1f, inks[line], 0f)
            }
        }
    }
}
