package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesMotion
import dev.sadakat.qiraat.shared.designsystem.arches.VoiceArches
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/**
 * Not a check: writes the hero's frames (the sky and the voice arches in motion) to `build/arches-frames`,
 * for an animation to review the motion by. Runs only with ARCHES_FRAMES set:
 * `ARCHES_FRAMES=1 ./gradlew :shared:jvmTest --tests '*ArchesFramesRecorder*'`.
 */
@OptIn(ExperimentalTestApi::class)
class ArchesFramesRecorderTest {

    @Test
    fun recordFrames() {
        assumeTrue(System.getenv("ARCHES_FRAMES") != null)
        val out = File("build/arches-frames").apply { mkdirs() }
        val seconds = mutableFloatStateOf(0f)
        runDesktopComposeUiTest(width = 824, height = 840) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    CelestialTheme(night = true, clock = { seconds.floatValue }) {
                        Box(Modifier.fillMaxSize()) {
                            CelestialSky(Modifier.fillMaxSize(), glowCenter = Offset(0.5f, 0.45f))
                            VoiceArches(
                                motion = { ArchesMotion(time = seconds.floatValue, energy = 0.4f) },
                                colors = Celestial.colors.arches,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
            repeat(FRAMES) { frame ->
                seconds.floatValue = frame / FPS
                waitForIdle()
                ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(out, "frame_%03d.png".format(frame)))
            }
        }
    }

    private companion object {
        const val FPS = 15f
        const val FRAMES = 150
    }
}
