package dev.sadakat.qiraat.shared.presentation.stories

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import dev.sadakat.qiraat.core.domain.stories.ScenePicture
import dev.sadakat.qiraat.shared.designsystem.Celestial
import kotlin.math.max

/** The space the pictures are drawn in. It fills the picture's place from the top, and is cut at the sides. */
internal const val SCENE_WIDTH = 390f
internal const val SCENE_HEIGHT = 440f

private const val STEP_MS = 900

/**
 * [picture] as it is after [touched] touches, each step fading into the next. The sea, the ship and the
 * bubbles move with the sky's clock, so reduced motion stills them.
 */
@Composable
internal fun SceneDrawing(picture: ScenePicture, touched: Int, modifier: Modifier = Modifier) {
    val clock = Celestial.clock
    val step by animateFloatAsState(touched.toFloat(), if (Celestial.reduceMotion) snap() else tween(STEP_MS))
    Canvas(modifier.clipToBounds()) {
        val scale = max(size.width / SCENE_WIDTH, size.height / SCENE_HEIGHT)
        withTransform({
            translate(left = (size.width - SCENE_WIDTH * scale) / 2f)
            scale(scale, scale, Offset.Zero)
        }) { draw(picture, clock.seconds(), step) }
    }
}

private fun DrawScope.draw(picture: ScenePicture, time: Float, step: Float) = when (picture) {
    ScenePicture.SHORE -> shore(time)
    ScenePicture.SHIP -> shipAtSea(time)
    ScenePicture.STORM -> storm(time)
    ScenePicture.DEEP -> deep(time)
    ScenePicture.DARK -> dark(time, step)
    ScenePicture.RISE -> rise(time)
    ScenePicture.VINE -> vine(time, step)
    ScenePicture.TOWN -> town(time, step)
}

/** How far [step] is into its [nth] step, 0..1. */
internal fun into(step: Float, nth: Int): Float = (step - (nth - 1)).coerceIn(0f, 1f)
