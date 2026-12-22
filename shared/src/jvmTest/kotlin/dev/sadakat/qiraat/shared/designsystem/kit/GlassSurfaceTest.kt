package dev.sadakat.qiraat.shared.designsystem.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** `CelestialContrastTest` counts on one layer of glass under any text. */
@OptIn(ExperimentalTestApi::class)
class GlassSurfaceTest {

    @Test
    fun `a pane inside another adds no second layer of glass at night`() {
        val one = centreOf { GlassSurface { Box(Modifier.fillMaxSize()) } }
        val two = centreOf {
            GlassSurface { GlassSurface(Modifier.padding(20.dp)) { Box(Modifier.fillMaxSize()) } }
        }

        assertNotEquals("the pane is drawn", Color.Black, one)
        assertEquals(one, two)
    }

    @Test
    fun `glass on a dense surface keeps its fill`() {
        val dense = centreOf { GlassSurface(strong = true) { Box(Modifier.fillMaxSize()) } }
        val glass = centreOf {
            GlassSurface(strong = true) { GlassSurface(Modifier.padding(20.dp)) { Box(Modifier.fillMaxSize()) } }
        }

        assertNotEquals(dense, glass)
    }

    private fun centreOf(pane: @Composable () -> Unit): Color {
        var centre = Color.Unspecified
        runDesktopComposeUiTest {
            setContent {
                CelestialTheme(night = true, clock = { 0f }) {
                    Box(Modifier.size(200.dp).background(Color.Black)) { pane() }
                }
            }
            val pixels = onRoot().captureToImage().toPixelMap()
            centre = pixels[100, 100]
        }
        return centre
    }
}
