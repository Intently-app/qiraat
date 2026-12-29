package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import io.github.takahirom.roborazzi.captureRoboImage

/** A phone-sized window: 412 × 892 dp at 2× (Pixel-class width). */
private const val PHONE_WIDTH_DP = 412
private const val PHONE_HEIGHT_DP = 892
private const val PHONE_DENSITY = 2f

private const val SMALL_WIDTH_DP = 360
private const val SMALL_HEIGHT_DP = 640

/** The moment of the sky's motion goldens are drawn at: stars mid-twinkle, the arches mid-ripple. */
internal const val GOLDEN_SECONDS = 3.2f

/**
 * Renders [content] in a Celestial phone at [seconds] into the golden `name.png`. The sky's clock
 * is held still, so the frame is the same on every run. [reduceMotion] settles the screen's own
 * animations (scrolls, the word pulse) at once: each frame they would run draws the whole sky on
 * the CPU here, which is what makes an animated golden slow.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)
internal fun phoneSnapshot(
    name: String,
    night: Boolean,
    seconds: Float = GOLDEN_SECONDS,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) = runDesktopComposeUiTest(
    width = (PHONE_WIDTH_DP * PHONE_DENSITY).toInt(),
    height = (PHONE_HEIGHT_DP * PHONE_DENSITY).toInt(),
) {
    setContent {
        CompositionLocalProvider(LocalDensity provides Density(PHONE_DENSITY)) {
            CelestialTheme(night = night, reduceMotion = reduceMotion, clock = { seconds }, content = content)
        }
    }
    onRoot().captureGolden(name)
}

/**
 * Runs [test] on a small phone, where a tall text and a picture have the least room. Clock and motion stand still.
 * At a low [density] every frame is drawn much faster, for a test with many of them and no picture.
 */
@OptIn(ExperimentalTestApi::class)
internal fun onSmallPhone(
    night: Boolean,
    content: @Composable () -> Unit,
    density: Float = PHONE_DENSITY,
    textSize: Float = 1f,
    test: ComposeUiTest.() -> Unit,
) = runDesktopComposeUiTest(
    width = (SMALL_WIDTH_DP * density).toInt(),
    height = (SMALL_HEIGHT_DP * density).toInt(),
) {
    setContent {
        CompositionLocalProvider(LocalDensity provides Density(density, textSize)) {
            CelestialTheme(night = night, reduceMotion = true, clock = { GOLDEN_SECONDS }, content = content)
        }
    }
    test()
}

/**
 * Compares this with the golden `name.png`, or records it. Goldens are recorded on a Mac, which draws
 * letters as an iPhone does and slightly bolder than Linux: up to 8.8 % of a page full of text differs there
 * (issues 91 and 187). So the Mac is the judge, at 0.1 %: a missing button is about 5 %, a letter off its
 * place 0.2 %. Linux only catches a screen that is broken as a whole.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal fun SemanticsNodeInteraction.captureGolden(name: String) {
    val allowed = if (onMac) 0.001f else 0.1f
    var different: Float? = null
    val options = RoborazziOptions.CompareOptions(
        imageComparator = SimpleImageComparator(maxDistance = if (onMac) MAC_SAME_COLOR else LINUX_SAME_COLOR),
        resultValidator = {
            val share = it.pixelDifferences.toFloat() / it.pixelCount
            different = share
            share <= allowed
        },
    )
    try {
        captureRoboImage(
            "src/jvmTest/screenshots/$name.png",
            roborazziOptions = RoborazziOptions(compareOptions = options),
        )
    } catch (changed: AssertionError) {
        // Pictures of two sizes are never compared.
        val what = different?.let { "${it * 100} % of it is drawn differently, ${allowed * 100} % may be" }
        throw AssertionError("$name: ${what ?: "there is no golden of this size"}", changed)
    }
}

private val onMac = System.getProperty("os.name").startsWith("Mac")

/** How far two colours may be apart and count as the same: about one step of 255, Roborazzi's own measure. */
private const val MAC_SAME_COLOR = 0.007f

/**
 * Five steps of 255, which no eye sees. Linux rounds a dark gradient otherwise than the Mac: 17.5 % of the
 * pixels in a scene of the story differ by a step or two, and 1.5 % by more than this (issue 227).
 */
private const val LINUX_SAME_COLOR = 0.02f
