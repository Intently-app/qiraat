// A drawing: its numbers are places on the pictures' sheet, and naming each would say nothing more.
@file:Suppress("MagicNumber")

package dev.sadakat.qiraat.shared.presentation.stories

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.sin

internal fun svg(path: String): Path = PathParser().parsePathString(path).toPath()

private const val STAR_COUNT = 46

/** Under the story's name. */
private const val STARS_FROM = 56
private const val WAVE_LENGTH = 80f
private const val WAVE_SWAY = 14f

/** The whole picture in a gradient from its top to [bottom]. */
internal fun DrawScope.backdrop(colors: List<Color>, bottom: Float = SCENE_HEIGHT) = drawRect(
    Brush.verticalGradient(colors, startY = 0f, endY = bottom),
    size = Size(SCENE_WIDTH, SCENE_HEIGHT),
)

/** Stars down to [floor], each in its place, twinkling on its own. */
internal fun DrawScope.stars(time: Float, floor: Int, alpha: Float = 1f) {
    for (i in 0 until STAR_COUNT) {
        val x = (i * i * 37 + i * 113) % SCENE_WIDTH.toInt()
        val y = STARS_FROM + (i * i * 53 + i * 71) % (floor - STARS_FROM)
        val twinkle = 0.45f + (i % 4) * 0.13f + 0.12f * sin(time * 1.3f + i)
        drawCircle(ScenePaint.star, 0.9f + (i % 3) * 0.5f, Offset(x.toFloat(), y.toFloat()), twinkle * alpha)
    }
}

/** A light at [centre]: a glow [radius] wide around a [core]. */
internal fun DrawScope.lamp(centre: Offset, radius: Float, core: Float, alpha: Float = 1f) {
    val glow = listOf(ScenePaint.lamp.copy(alpha = 0.55f), ScenePaint.lamp.copy(alpha = 0f))
    drawCircle(Brush.radialGradient(glow, centre, radius), radius, centre, alpha)
    drawCircle(ScenePaint.light, core, centre, alpha)
}

/** A sea whose waves run at [level], swaying; every layer keeps its own time. */
internal fun DrawScope.sea(level: Float, color: Color, time: Float, crest: Float = 11f, alpha: Float = 1f) {
    val waves = Path().apply {
        moveTo(-WAVE_LENGTH, level)
        var x = -WAVE_LENGTH
        while (x < SCENE_WIDTH + WAVE_LENGTH) {
            quadraticTo(x + WAVE_LENGTH / 4, level - crest, x + WAVE_LENGTH / 2, level)
            quadraticTo(x + WAVE_LENGTH * 3 / 4, level + crest, x + WAVE_LENGTH, level)
            x += WAVE_LENGTH
        }
        lineTo(x, SCENE_HEIGHT)
        lineTo(-WAVE_LENGTH, SCENE_HEIGHT)
        close()
    }
    translate(left = WAVE_SWAY * sin(time * 0.7f + level)) { drawPath(waves, color, alpha) }
}

/** Bubbles going up from the deep, slowly. */
internal fun DrawScope.bubbles(time: Float, alpha: Float) {
    for (i in 0 until 16) {
        val rise = (i * 61f + time * (14 + i % 5 * 4)) % 380f
        val x = 95f + (i * 83) % 200 + 6f * sin(time + i)
        drawCircle(ScenePaint.star, 1.6f + i % 4, Offset(x, 400f - rise), alpha * (1f - rise / 420f))
    }
}

/** Light from above, in shafts. */
internal fun DrawScope.shafts(alpha: Float) {
    for ((left, right, strength) in listOf(
        Triple(20f, 180f, 0.5f),
        Triple(110f, 280f, 1f),
        Triple(215f, 372f, 0.55f),
    )) {
        val shaft = Path().apply {
            moveTo(175f, -30f)
            lineTo(215f, -30f)
            lineTo(right, SCENE_HEIGHT)
            lineTo(left, SCENE_HEIGHT)
            close()
        }
        val fade = listOf(ScenePaint.light.copy(alpha = 0.6f), ScenePaint.light.copy(alpha = 0f))
        drawPath(shaft, Brush.verticalGradient(fade, startY = 0f, endY = 400f), alpha * strength)
    }
}

private val hull by lazy { svg("M88 330H302L272 380Q195 394 120 380Z") }
private val hullSide by lazy { svg("M107 354Q195 366 286 354L272 380Q195 394 120 380Z") }
private val mainSail by lazy { svg("M200 196Q282 246 270 314Q236 322 200 314Z") }
private val foreSail by lazy { svg("M187 212Q134 256 134 314Q160 320 187 314Z") }

/** A laden ship, riding the waves; [heave] is how high they are. */
internal fun DrawScope.ship(time: Float, heave: Float) = withTransform({
    rotate(3f * heave * sin(time * 0.9f), Offset(195f, 350f))
    translate(top = 4f * heave * sin(time * 1.1f + 1f))
}) {
    drawLine(ScenePaint.gold, Offset(193f, 186f), Offset(193f, 332f), strokeWidth = 5f, cap = StrokeCap.Round)
    drawPath(foreSail, ScenePaint.sailShade)
    drawPath(mainSail, ScenePaint.sail)
    for ((x, y) in listOf(112f to 306f, 138f to 306f, 125f to 283f, 226f to 306f, 252f to 306f)) {
        drawRoundRect(ScenePaint.cargo, Offset(x, y), Size(24f, 24f), CornerRadius(3f))
        drawLine(ScenePaint.hullDark, Offset(x + 12f, y + 2f), Offset(x + 12f, y + 22f), strokeWidth = 1.5f)
    }
    drawPath(hull, ScenePaint.hull)
    drawPath(hullSide, ScenePaint.hullDark)
    drawRoundRect(ScenePaint.gold, Offset(84f, 326f), Size(222f, 9f), CornerRadius(4f))
}

private val fishBody by lazy {
    svg(
        "M46 326C64 262 150 226 236 248C278 259 304 284 318 306C326 284 342 266 372 258C366 286 356 306 344 320" +
            "C358 336 366 356 370 382C342 376 324 360 314 340C290 372 238 392 176 392C104 392 56 368 46 326Z",
    )
}
private val fishBelly by lazy { svg("M50 338C96 366 190 376 292 356C262 382 220 392 176 392C108 392 62 372 50 338Z") }
private val fishFin by lazy { svg("M168 350C178 378 202 398 230 404C228 382 222 364 208 350Z") }

private const val FISH_SIZE = 0.84f

/** The great fish: its outline in the dark, more than itself. */
internal fun DrawScope.fish(time: Float, alpha: Float = 1f, top: Float = 0f) = withTransform({
    translate(left = 6f * sin(time * 0.4f), top = top + 5f * sin(time * 0.6f))
    scale(FISH_SIZE, FISH_SIZE, Offset(200f, 320f))
}) {
    drawPath(fishBody, ScenePaint.fish, alpha)
    drawPath(fishBelly, ScenePaint.fishEdge, alpha * 0.16f)
    drawPath(fishBody, ScenePaint.fishEdge, alpha * 0.8f, Stroke(1.8f))
    drawPath(fishFin, ScenePaint.fish, alpha)
    drawPath(fishFin, ScenePaint.fishEdge, alpha * 0.6f, Stroke(1.4f))
    for (i in 0 until 4) {
        val y = 344f + i * 9f
        val from = Offset(70f + i * 12f, y)
        drawLine(
            ScenePaint.fishEdge,
            from,
            Offset(from.x + 74f, y + 7f),
            1.2f,
            StrokeCap.Round,
            alpha =
            alpha * 0.35f,
        )
    }
    drawCircle(ScenePaint.light, 3.6f, Offset(98f, 314f), alpha)
}
