// A drawing: its numbers are places on the pictures' sheet, and naming each would say nothing more.
@file:Suppress("MagicNumber")

package dev.sadakat.qiraat.shared.presentation.stories

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import dev.sadakat.qiraat.core.domain.stories.ScenePicture
import kotlin.math.sin

// One function per picture, back to front.

internal fun DrawScope.shore(time: Float) {
    backdrop(listOf(ScenePaint.night, ScenePaint.nightLow, ScenePaint.lamp), bottom = 380f)
    stars(time, floor = 150, alpha = 0.8f)
    lamp(Offset(195f, 292f), radius = 170f, core = 40f)
    sea(318f, ScenePaint.seaFar, time, crest = 6f)
    for (i in 0 until 6) {
        val width = 74f - i * 9f + 6f * sin(time + i)
        val y = 326f + i * 9f
        drawLine(
            ScenePaint.light,
            Offset(195f - width / 2, y),
            Offset(195f + width / 2, y),
            2.4f,
            StrokeCap.Round,
            alpha = 0.5f,
        )
    }
    sea(362f, ScenePaint.sea, time, crest = 8f)
    drawPath(shoreSand, ScenePaint.sandDark)
}

private val shoreSand by lazy { svg("M0 412Q130 372 390 398V440H0Z") }

internal fun DrawScope.shipAtSea(time: Float) {
    backdrop(listOf(ScenePaint.night, ScenePaint.nightLow))
    stars(time, floor = 250)
    sea(338f, ScenePaint.seaFar, time)
    ship(time, heave = 1f)
    sea(372f, ScenePaint.sea, time + 2f)
    sea(406f, ScenePaint.seaNear, time)
}

internal fun DrawScope.storm(time: Float) {
    backdrop(listOf(ScenePaint.abyss, ScenePaint.nightLow, ScenePaint.seaNear))
    // A slow glow, never a flash.
    drawPath(lightning, ScenePaint.light, 0.75f + 0.25f * sin(time * 0.8f), Stroke(4f, cap = StrokeCap.Round))
    for ((x, y, r) in CLOUDS) drawCircle(ScenePaint.nightLow, r, Offset(x, y))
    for ((x, y, r) in CLOUDS) drawCircle(ScenePaint.night, r, Offset(x + 14f, y - 22f), alpha = 0.55f)
    for (i in 0 until RAIN) {
        val y = 120f + (i * 47f + time * 160f) % 260f
        val x = (i * 71f) % (SCENE_WIDTH + 60f)
        drawLine(ScenePaint.fishEdge, Offset(x, y), Offset(x - 7f, y + 20f), 1.4f, StrokeCap.Round, alpha = 0.4f)
    }
    sea(322f, ScenePaint.seaFar, time * 1.5f, crest = 20f)
    ship(time * 1.4f, heave = 2.6f)
    sea(362f, ScenePaint.sea, time * 1.5f + 2f, crest = 22f)
    sea(400f, ScenePaint.seaNear, time * 1.5f, crest = 18f)
}

private const val RAIN = 34
private val lightning by lazy { svg("M306 96L280 154L302 154L276 216") }
private val CLOUDS = listOf(
    Triple(20f, 40f, 66f),
    Triple(96f, 62f, 58f),
    Triple(170f, 34f, 62f),
    Triple(246f, 60f, 60f),
    Triple(322f, 40f, 64f),
    Triple(382f, 62f, 50f),
)

internal fun DrawScope.deep(time: Float) {
    backdrop(listOf(ScenePaint.seaFar, ScenePaint.seaNear, ScenePaint.seaDeep, ScenePaint.abyss))
    shafts(alpha = 0.3f)
    // The ship's keel, far above.
    drawOval(ScenePaint.seaDeep, Offset(150f, 16f), Size(90f, 18f), alpha = 0.8f)
    bubbles(time, alpha = 0.35f)
    fish(time, top = -70f)
}

/**
 * One darkness after the other: the night, the sea, the fish. Then light from above, through the water. It stays
 * outside the fish, so that nothing in the picture can be taken for the prophet.
 */
internal fun DrawScope.dark(time: Float, step: Float) {
    val sea = into(step, 1)
    val fish = into(step, 2)
    val light = into(step, 3)
    backdrop(listOf(ScenePaint.abyss, ScenePaint.night))
    stars(time, floor = 230, alpha = 1f - sea * 0.75f)
    sea(300f - 230f * sea, ScenePaint.seaNear, time)
    sea(340f - 200f * sea, ScenePaint.seaDeep, time + 2f)
    drawRect(ScenePaint.abyss, size = Size(SCENE_WIDTH, SCENE_HEIGHT), alpha = 0.35f * sea + 0.15f * fish)
    lamp(Offset(195f, 10f), radius = 60f + 150f * light, core = 0f, alpha = light)
    shafts(alpha = 0.7f * light)
    fish(time, alpha = fish, top = -90f)
}

internal fun DrawScope.rise(time: Float) {
    backdrop(listOf(ScenePaint.seaFar, ScenePaint.sea, ScenePaint.seaNear))
    lamp(Offset(195f, 10f), radius = 210f, core = 0f)
    sea(70f, ScenePaint.seaFar, time, crest = 9f, alpha = 0.6f)
    sea(150f, ScenePaint.sea, time + 1f, alpha = 0.5f)
    shafts(alpha = 0.7f)
    bubbles(time, alpha = 0.75f)
}

/** The bare shore, and the vine that grows over it, a third with every touch. */
internal fun DrawScope.vine(time: Float, step: Float) {
    backdrop(listOf(ScenePaint.nightLow, ScenePaint.seaFar, ScenePaint.sail), bottom = 330f)
    lamp(Offset(308f, 92f), radius = 100f, core = 28f)
    sea(262f, ScenePaint.seaFar, time, crest = 6f)
    drawPath(vineHill, ScenePaint.sand)
    drawPath(vineSand, ScenePaint.sandDark, alpha = 0.6f)
    val grown = VINE_SPROUT + (1f - VINE_SPROUT) * step / VINE_STEPS
    val stem = Path()
    PathMeasure().apply { setPath(vineStem, false) }.run { getSegment(0f, length * grown, stem, true) }
    drawPath(stem, ScenePaint.leafDark, style = Stroke(6.5f, cap = StrokeCap.Round))
    val measure = PathMeasure().apply { setPath(vineStem, false) }
    for (i in 0 until LEAVES) {
        val at = (i + 0.6f) / LEAVES
        val size = ((grown - at) * 9f).coerceIn(0f, 1f)
        if (size == 0f) continue
        val root = measure.getPosition(measure.length * at)
        val side = if (i % 2 == 0) 1f else -1f
        withTransform({
            translate(root.x, root.y)
            rotate(side * 58f - 20f + 2.5f * sin(time + i), Offset.Zero)
            scale(size, size, Offset.Zero)
        }) {
            drawPath(vineLeaf, if (i % 2 == 0) ScenePaint.leaf else ScenePaint.leafDark)
            drawLine(ScenePaint.leafDark, Offset.Zero, Offset(0f, -30f), 1.4f, alpha = 0.7f)
        }
    }
    val ripe = into(step, VINE_STEPS)
    for (at in GOURDS) {
        val top = measure.getPosition(measure.length * at)
        withTransform({
            translate(top.x, top.y)
            rotate(3f * sin(time * 0.8f + at * 9f), Offset.Zero)
            scale(ripe, ripe, Offset.Zero)
        }) { drawPath(gourd, ScenePaint.gourd) }
    }
}

private val VINE_STEPS = ScenePicture.VINE.touches
private const val VINE_SPROUT = 0.14f
private const val LEAVES = 11
private val GOURDS = listOf(0.52f, 0.76f)
private val vineHill by lazy { svg("M0 318Q150 272 390 322V440H0Z") }
private val vineSand by lazy { svg("M0 372Q210 326 390 380V440H0Z") }
private val vineStem by lazy { svg("M84 352C92 300 70 236 102 188C138 134 236 122 286 162C316 186 322 214 318 244") }
private val vineLeaf by lazy {
    svg("M0 0C-6 -8 -24 -8 -24 -24C-24 -36 -12 -40 -8 -34C-6 -46 6 -46 8 -34C12 -40 24 -36 24 -24C24 -8 6 -8 0 0Z")
}
private val gourd by lazy {
    svg("M0 0C-3 10 -8 14 -8 22C-8 28 -14 32 -14 42C-14 54 -7 60 0 60C7 60 14 54 14 42C14 32 8 28 8 22C8 14 3 10 0 0Z")
}

/** The town, a quarter of its windows lit with every touch. */
internal fun DrawScope.town(time: Float, step: Float) {
    backdrop(listOf(ScenePaint.night, ScenePaint.nightLow), bottom = 400f)
    stars(time, floor = 200)
    for ((x, top, width) in FAR_HOUSES) house(x, top, width, ScenePaint.seaNear)
    for ((n, house) in HOUSES.withIndex()) {
        val (x, top, width) = house
        house(x, top, width, if (n % 2 == 0) TOWN_WALL else TOWN_WALL_SHADE)
        for (row in 0 until 4) {
            for (column in 0 until 2) {
                val lit = into(step, (n * 3 + row * 2 + column) % ScenePicture.TOWN.touches + 1)
                window(x + width * (0.24f + column * 0.34f), top + 46f + row * 36f, width * 0.18f, lit)
            }
        }
    }
    drawRect(ScenePaint.night, Offset(0f, 404f), Size(SCENE_WIDTH, 40f))
}

private val TOWN_WALL = Color(0xFF2A3870)
private val TOWN_WALL_SHADE = Color(0xFF212C5C)
private val HOUSES = listOf(
    Triple(10f, 246f, 74f),
    Triple(88f, 206f, 62f),
    Triple(154f, 264f, 60f),
    Triple(218f, 184f, 76f),
    Triple(298f, 236f, 84f),
)
private val FAR_HOUSES = listOf(
    Triple(-14f, 210f, 60f),
    Triple(52f, 176f, 54f),
    Triple(128f, 200f, 62f),
    Triple(190f, 164f, 48f),
    Triple(270f, 188f, 58f),
    Triple(336f, 172f, 60f),
)

/** A house under a small dome. */
private fun DrawScope.house(x: Float, top: Float, width: Float, color: Color) {
    val wall = Path().apply {
        moveTo(x, SCENE_HEIGHT)
        lineTo(x, top)
        quadraticTo(x + width / 2, top - 46f, x + width, top)
        lineTo(x + width, SCENE_HEIGHT)
        close()
    }
    drawPath(wall, color)
}

/** An arched window, dark until [lit]. */
private fun DrawScope.window(x: Float, y: Float, width: Float, lit: Float) {
    val opening = Path().apply {
        moveTo(x, y + 14f)
        lineTo(x, y)
        quadraticTo(x + width / 2, y - 12f, x + width, y)
        lineTo(x + width, y + 14f)
        close()
    }
    drawPath(opening, ScenePaint.night, alpha = 0.6f)
    if (lit == 0f) return
    lamp(Offset(x + width / 2, y + 4f), radius = 24f, core = 0f, alpha = 0.5f * lit)
    drawPath(opening, ScenePaint.light, alpha = lit)
}
