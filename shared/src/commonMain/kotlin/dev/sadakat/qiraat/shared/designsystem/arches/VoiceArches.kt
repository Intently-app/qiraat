package dev.sadakat.qiraat.shared.designsystem.arches

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The arches' light: [line] for the standing arches, [ripple] for the arches rippling out, [core]
 * the voice at their foot, [glow] the warmth around it and on the floor, [spark] the motes that
 * climb the arches. [additive] adds light to the sky (night); otherwise it is painted over it
 * (dawn, where adding light to a pale sky would only wash it out).
 */
@Immutable
data class ArchesColors(
    val line: Color,
    val ripple: Color,
    val core: Color,
    val glow: Color,
    val spark: Color,
    val additive: Boolean,
)

/**
 * Where the arches are in their motion: [time] in seconds drives every movement; [energy] (0..1) is
 * how strongly the voice sounds, which a recitation raises on every word; [tilt] (-1..1) lifts or
 * lowers them a little, as the page scrolls.
 */
@Immutable
data class ArchesMotion(val time: Float = 0f, val energy: Float = 0f, val tilt: Float = 0f)

/**
 * Qira'at's voice arches, the logo in light: a voice glowing at the foot of three pointed arches
 * (the mihrab's), with arches of light rippling out from it, brighter the stronger the recitation.
 * Motes of light climb the standing arches.
 *
 * Drawn on a Canvas every frame from [motion], read only while drawing: the arches redraw as they
 * move but never recompose. With time stopped (Reduce motion) they stand still.
 */
@Composable
fun VoiceArches(motion: () -> ArchesMotion, colors: ArchesColors, modifier: Modifier = Modifier) {
    Spacer(modifier.drawBehind { drawArches(motion(), colors) })
}

private const val RIPPLES = 3
private const val RIPPLE_SPEED = 0.32f
private const val MOTES = 9

internal fun DrawScope.drawArches(motion: ArchesMotion, colors: ArchesColors) {
    val t = motion.time
    val energy = motion.energy.coerceIn(0f, 1f)
    val unit = min(size.width * 0.3f, size.height * 0.3f)
    // The foot of the arches: the voice sits here. It floats a little.
    val foot = Offset(
        size.width / 2f,
        size.height * 0.62f + sin(t * 0.7f) * unit * 0.03f + motion.tilt * unit * 0.12f,
    )
    val blend = if (colors.additive) BlendMode.Plus else BlendMode.SrcOver

    drawFloor(foot, unit, colors.glow, energy)
    // Ripples first, behind the standing arches: each grows out of the voice and fades as it goes.
    repeat(RIPPLES) { i ->
        val phase = ((t * RIPPLE_SPEED + i.toFloat() / RIPPLES) % 1f + 1f) % 1f
        val scale = 0.25f + phase * 1.35f
        val fade = (1f - phase).pow(1.6f) * (0.12f + 0.88f * energy)
        glowStroke(archPath(foot, ArchGeometry.OUTER, unit * scale), colors.ripple, fade, unit / 90f, blend)
    }
    ArchGeometry.STANDING.forEachIndexed { i, arch ->
        // Each arch breathes on its own beat, and brightens with the voice.
        val breath = 1f + 0.015f * sin(t * 1.3f + i * 1.7f)
        val brightness = 0.55f + 0.25f * i.toFloat() / ArchGeometry.STANDING.size + 0.35f * energy
        glowStroke(archPath(foot, arch, unit * breath), colors.line, brightness, unit * arch.width / 110f, blend)
    }
    drawMotes(motion, foot, unit, colors, blend)
    drawVoice(foot, unit, breath = 1f + 0.08f * sin(t * 2.1f) + 0.35f * energy, colors, blend)
}

/**
 * One pointed arch, in units of the drawing: [halfWidth] across, its arcs of [radius] springing at
 * [spring] above the foot, its legs standing on the foot line. [width] is its stroke, relative.
 */
internal data class Arch(val halfWidth: Float, val radius: Float, val spring: Float, val width: Float)

/** The logo's three arches (scripts/build_logo.py draws the same), in units of the outer arch's span. */
internal object ArchGeometry {
    val STANDING = listOf(
        Arch(halfWidth = 0.33f, radius = 0.47f, spring = 0.55f, width = 3.6f),
        Arch(halfWidth = 0.67f, radius = 0.94f, spring = 0.63f, width = 3.0f),
        Arch(halfWidth = 1.0f, radius = 1.41f, spring = 0.71f, width = 2.4f),
    )
    val OUTER = STANDING.last()

    /** Where the two arcs of [arch] meet, as an angle on the left arc's circle (radians, y down). */
    fun apexAngle(arch: Arch): Float = -kotlin.math.acos(-(arch.radius - arch.halfWidth) / arch.radius)

    /** How high the apex of [arch] stands above its spring line, in the same units. */
    fun apexRise(arch: Arch): Float = arch.radius * sin(-apexAngle(arch))
}

/** [arch] as a path, its foot at [foot] and one unit [unit] pixels: up the left leg, over, down the right. */
internal fun archPath(foot: Offset, arch: Arch, unit: Float): Path {
    val left = foot.x - arch.halfWidth * unit
    val right = foot.x + arch.halfWidth * unit
    val spring = foot.y - arch.spring * unit
    val r = arch.radius * unit
    val leftCentre = Offset(left + r, spring)
    val rightCentre = Offset(right - r, spring)
    val apexDegrees = ArchGeometry.apexAngle(arch) * 180f / PI.toFloat()
    return Path().apply {
        moveTo(left, foot.y)
        lineTo(left, spring)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(leftCentre, r),
            startAngleDegrees = 180f,
            sweepAngleDegrees = apexDegrees + 180f,
            forceMoveTo = false,
        )
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(rightCentre, r),
            startAngleDegrees = -180f - apexDegrees,
            sweepAngleDegrees = 180f + apexDegrees,
            forceMoveTo = false,
        )
        lineTo(right, foot.y)
    }
}

/** A line of light: a wide soft glow, a narrower halo and a fine core. */
private fun DrawScope.glowStroke(path: Path, color: Color, brightness: Float, width: Float, blend: BlendMode) {
    listOf(7f to 0.06f, 3f to 0.16f, 1.1f to 0.85f).forEach { (thickness, alpha) ->
        drawPath(
            path,
            color.copy(alpha = (color.alpha * alpha * brightness).coerceIn(0f, 1f)),
            style = Stroke(width = width * thickness, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = blend,
        )
    }
}

/** The voice: a soft orb at the arches' foot, [breath] times its resting size, in a wide halo. */
private fun DrawScope.drawVoice(foot: Offset, unit: Float, breath: Float, colors: ArchesColors, blend: BlendMode) {
    val center = Offset(foot.x, foot.y - unit * 0.16f)
    val halo = unit * 1.3f * breath
    drawCircle(
        Brush.radialGradient(
            0f to colors.glow.copy(alpha = colors.glow.alpha * 0.3f),
            0.45f to colors.glow.copy(alpha = colors.glow.alpha * 0.08f),
            1f to colors.glow.copy(alpha = 0f),
            center = center,
            radius = halo,
        ),
        radius = halo,
        center = center,
        blendMode = blend,
    )
    val orb = unit * 0.13f * breath
    drawCircle(
        Brush.radialGradient(
            0f to colors.core,
            0.35f to colors.core.copy(alpha = 0.85f),
            0.7f to colors.glow.copy(alpha = colors.glow.alpha * 0.45f),
            1f to colors.glow.copy(alpha = 0f),
            center = center,
            radius = orb,
        ),
        radius = orb,
        center = center,
        blendMode = blend,
    )
}

/** The light on the floor under the arches, which grounds them. */
private fun DrawScope.drawFloor(foot: Offset, unit: Float, glow: Color, energy: Float) {
    val radius = unit * 1.4f
    scale(scaleX = 1f, scaleY = 0.14f, pivot = foot) {
        drawCircle(
            Brush.radialGradient(
                0f to glow.copy(alpha = glow.alpha * (0.3f + 0.25f * energy)),
                1f to glow.copy(alpha = 0f),
                center = foot,
                radius = radius,
            ),
            radius = radius,
            center = foot,
        )
    }
}

/**
 * Motes of light climbing the standing arches from their feet to the apex and down again, one arch
 * after another; faster while the voice is strong.
 */
private fun DrawScope.drawMotes(
    motion: ArchesMotion,
    foot: Offset,
    unit: Float,
    colors: ArchesColors,
    blend: BlendMode,
) {
    val t = motion.time
    val energy = motion.energy.coerceIn(0f, 1f)
    val dot = size.minDimension / 150f
    repeat(MOTES) { i ->
        val arch = ArchGeometry.STANDING[i % ArchGeometry.STANDING.size]
        val along = ((t * (0.05f + 0.04f * energy) + i * 0.37f) % 1f + 1f) % 1f
        val p = pointOnArch(foot, arch, unit, along)
        val strength = 0.4f + 0.6f * sin(along * PI.toFloat())
        val glowRadius = dot * 4f
        drawCircle(
            Brush.radialGradient(
                0f to colors.spark.copy(alpha = 0.6f * strength),
                1f to colors.spark.copy(alpha = 0f),
                center = p,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = p,
            blendMode = blend,
        )
        drawCircle(colors.core.copy(alpha = strength), radius = dot * 0.8f, center = p, blendMode = blend)
    }
}

/** The point [along] (0..1) the way round [arch], from its left foot over the apex to its right foot. */
internal fun pointOnArch(foot: Offset, arch: Arch, unit: Float, along: Float): Offset {
    val apex = ArchGeometry.apexAngle(arch)
    val leg = arch.spring
    val arcLength = arch.radius * (apex + PI.toFloat())
    val half = leg + arcLength
    val s = along.coerceIn(0f, 1f) * half * 2f
    val mirrored = s > half
    val d = if (mirrored) half * 2f - s else s
    val local = if (d <= leg) {
        Offset(-arch.halfWidth, -d)
    } else {
        val angle = PI.toFloat() + (d - leg) / arch.radius
        val cx = -arch.halfWidth + arch.radius
        Offset(cx + arch.radius * kotlin.math.cos(angle), -arch.spring + arch.radius * sin(angle))
    }
    val x = if (mirrored) -local.x else local.x
    return Offset(foot.x + x * unit, foot.y + local.y * unit)
}
