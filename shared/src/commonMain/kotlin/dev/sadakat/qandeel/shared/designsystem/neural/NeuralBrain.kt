package dev.sadakat.qandeel.shared.designsystem.neural

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import dev.sadakat.qandeel.shared.designsystem.Celestial
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * The web's palette: [node] the bright core of a resting neuron, [line] its connections, [signal]
 * the sparks that travel them, [glow] the halo of thought around the whole brain. All of it is
 * drawn additively, light on a dark sky.
 */
@Immutable
data class NeuralColors(val node: Color, val line: Color, val signal: Color, val glow: Color) {
    companion object {
        /** Ice and aurora: cyan neurons, azure lines, lavender sparks, an indigo halo. */
        val aurora = NeuralColors(
            node = Color(0xFFA5E8FF),
            line = Color(0xFF53B4FF),
            signal = Color(0xFFE9DCFF),
            glow = Color(0xFF3B50C2),
        )
    }
}

/** Where the mind is in its motion: [time] in seconds drives everything. */
@Immutable
data class NeuralMotion(val time: Float = 0f)

/**
 * An AI brain as a web of glowing neurons: nodes pulsing, waves of thought rippling out from a
 * wandering origin and travelling the connections as sparks, new links forming and fading, the
 * whole web turning slowly. It animates itself; pass [motion] only to drive it yourself (as the
 * tests do). Drawn in 3D on a Canvas every frame from that motion, read only while drawing: it
 * redraws as it moves but never recomposes.
 */
@Composable
fun NeuralBrain(
    modifier: Modifier = Modifier,
    colors: NeuralColors = NeuralColors.aurora,
    motion: (() -> NeuralMotion)? = null,
) {
    val self = remember { mutableFloatStateOf(0f) }
    if (motion == null && !Celestial.reduceMotion) {
        LaunchedEffect(Unit) {
            val start = withFrameNanos { it }
            while (true) {
                withFrameNanos { now -> self.floatValue = (now - start) / NANOS_PER_SECOND }
            }
        }
    }
    val drive: () -> NeuralMotion = motion ?: { NeuralMotion(self.floatValue) }
    Spacer(modifier.drawBehind { drawBrain(drive(), colors) })
}

private const val CAMERA_DISTANCE = 4f
private const val BUCKETS = 6
private const val NANOS_PER_SECOND = 1_000_000_000f

internal fun DrawScope.drawBrain(motion: NeuralMotion, colors: NeuralColors) {
    val t = motion.time
    val unit = min(size.width, size.height) * 0.3f
    // It floats a little, and leans as it turns, like a head in thought.
    val center = Offset(size.width / 2f, size.height / 2f + sin(t * 0.45f) * unit * 0.05f)
    val rotation = BrainRotation(yaw = t * 0.16f, pitch = 0.36f + 0.12f * sin(t * 0.21f))
    val blend = BlendMode.Plus
    val project = { v: Vec3 -> projected(v, rotation, center, unit) }

    drawHalo(center, unit, colors, t)

    val nodes = BrainWeb.nodes
    // Where each neuron is now, on screen and in depth, and how alive it is.
    val swayed = nodes.map { BrainWeb.sway(it, t) }
    val places = swayed.map(project)
    val alive = swayed.map { BrainWeb.excitement(it, t) }

    // Connections gathered into bands of brightness, far ones dim and thin, near ones bright.
    val near = Array(BUCKETS) { Path() }
    val far = Array(BUCKETS) { Path() }
    val lightOf = FloatArray(BrainWeb.edges.size)
    BrainWeb.edges.forEachIndexed { i, edge ->
        val light = connectionLight(edge, alive[edge.a], alive[edge.b], t)
        lightOf[i] = light
        if (light < 0.04f) return@forEachIndexed
        val pa = places[edge.a]
        val pb = places[edge.b]
        val path = (if (pa.depth + pb.depth < 0f) near else far)[(light * BUCKETS).toInt().coerceIn(0, BUCKETS - 1)]
        path.moveTo(pa.offset.x, pa.offset.y)
        path.lineTo(pb.offset.x, pb.offset.y)
    }
    for (level in 0 until BUCKETS) {
        val light = (level + 0.5f) / BUCKETS
        glowStroke(far[level], colors.line, light * 0.45f, unit / 120f, blend)
        glowStroke(near[level], colors.line, light * 1.15f, unit / 95f, blend)
    }

    // The neurons: each pulsing at its own pace, swelling as a wave passes through it.
    nodes.forEachIndexed { i, node ->
        val p = places[i]
        val pulse = 0.5f + 0.5f * sin(t * node.speed + node.phase)
        val dim = if (p.depth > 0f) 0.45f else 1f
        val brightness = (0.32f + 0.38f * pulse * pulse + 0.85f * alive[i]) * dim
        val radius = unit * 0.016f * node.weight * (1f + 0.22f * pulse + 0.55f * alive[i])
        drawNode(p.offset, radius, brightness.coerceIn(0f, 1f), colors, blend)
    }

    // The sparks: signals leaving one neuron for another, brightest as the wave crosses them.
    BrainWeb.edges.forEachIndexed { i, edge ->
        val light = lightOf[i]
        if (light < 0.14f) return@forEachIndexed
        val forward = edge.seed < 0.5f
        val from = if (forward) places[edge.a] else places[edge.b]
        val to = if (forward) places[edge.b] else places[edge.a]
        val progress = (t * edge.travel + edge.seed * 7f).mod(1f)
        val x = lerp(from.offset.x, to.offset.x, progress)
        val y = lerp(from.offset.y, to.offset.y, progress)
        val depth = lerp(from.depth, to.depth, progress)
        val envelope = sin(PI.toFloat() * progress)
        val dim = if (depth > 0f) 0.35f else 1f
        val strength = envelope * (0.3f + 0.7f * light) * dim
        drawSignal(Offset(x, y), unit * 0.006f * (1.2f + strength), strength, colors, blend)
    }
}

/** A point of model space on screen, with its depth (positive is behind the brain's centre). */
private class Projected(val offset: Offset, val depth: Float)

private fun projected(v: Vec3, rotation: BrainRotation, center: Offset, unit: Float): Projected {
    val p = rotation.apply(v)
    val scale = perspective(p.z, CAMERA_DISTANCE) * unit
    return Projected(Offset(center.x + p.x * scale, center.y + p.y * scale), p.z)
}

/**
 * How bright a connection is at [t]: ripples brighten it as they cross either end, and an
 * ephemeral one must also be present, faded in and out on its own slow cycle.
 */
private fun connectionLight(edge: Edge, excA: Float, excB: Float, t: Float): Float {
    val ripple = 0.26f + 0.62f * maxOf(excA, excB)
    if (!edge.ephemeral) return ripple
    val cycle = sin(t * edge.rate + edge.seed * (2f * PI).toFloat())
    val gate = ((cycle - 0.15f) / 0.85f).coerceIn(0f, 1f)
    return gate * ripple * 1.15f
}

/** A line of light: a wide soft glow, a narrower halo, and a fine core. */
private fun DrawScope.glowStroke(path: Path, color: Color, brightness: Float, width: Float, blend: BlendMode) {
    if (path.isEmpty) return
    listOf(7f to 0.06f, 3f to 0.16f, 1.1f to 0.85f).forEach { (thickness, alpha) ->
        drawPath(
            path,
            color.copy(alpha = color.alpha * alpha * brightness),
            style = Stroke(width = width * thickness, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = blend,
        )
    }
}

/** A neuron: a soft orb of light around a bright core. */
private fun DrawScope.drawNode(
    center: Offset,
    radius: Float,
    brightness: Float,
    colors: NeuralColors,
    blend: BlendMode,
) {
    val glow = radius * 3.2f
    drawCircle(
        Brush.radialGradient(
            0f to colors.node.copy(alpha = colors.node.alpha * 0.55f * brightness),
            0.4f to colors.node.copy(alpha = colors.node.alpha * 0.15f * brightness),
            1f to Color.Transparent,
            center = center,
            radius = glow,
        ),
        radius = glow,
        center = center,
        blendMode = blend,
    )
    drawCircle(
        colors.signal.copy(alpha = colors.signal.alpha * 0.9f * brightness),
        radius = radius * 0.5f,
        center = center,
        blendMode = blend,
    )
}

/** A signal crossing the web: a bright spark in a wider flash of light. */
private fun DrawScope.drawSignal(
    center: Offset,
    radius: Float,
    strength: Float,
    colors: NeuralColors,
    blend: BlendMode,
) {
    val glow = radius * 5f
    drawCircle(
        Brush.radialGradient(
            0f to colors.signal.copy(alpha = colors.signal.alpha * 0.8f * strength),
            1f to Color.Transparent,
            center = center,
            radius = glow,
        ),
        radius = glow,
        center = center,
        blendMode = blend,
    )
    drawCircle(
        colors.signal.copy(alpha = colors.signal.alpha * strength),
        radius = radius,
        center = center,
        blendMode = blend,
    )
}

/** The halo of thought around the whole brain, breathing slowly. */
private fun DrawScope.drawHalo(center: Offset, unit: Float, colors: NeuralColors, t: Float) {
    val radius = unit * 1.7f * (1f + 0.05f * sin(t * 0.4f))
    drawCircle(
        Brush.radialGradient(
            0f to colors.glow.copy(alpha = colors.glow.alpha * 0.22f),
            0.5f to colors.glow.copy(alpha = colors.glow.alpha * 0.08f),
            1f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
        blendMode = BlendMode.Plus,
    )
}

private fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t
