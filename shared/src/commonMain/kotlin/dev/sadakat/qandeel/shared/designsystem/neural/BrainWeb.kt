package dev.sadakat.qandeel.shared.designsystem.neural

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** A point in the brain's model space: y points down, the cerebrum roughly a unit-and-a-bit ball. */
internal data class Vec3(val x: Float, val y: Float, val z: Float)

/**
 * Turns model space towards the viewer: [yaw] about the vertical axis, then [pitch] about the
 * horizontal one (radians). The camera looks along +z, so a larger z is farther away.
 */
internal class BrainRotation(yaw: Float, pitch: Float) {
    private val cy = cos(yaw)
    private val sy = sin(yaw)
    private val cp = cos(pitch)
    private val sp = sin(pitch)

    fun apply(v: Vec3): Vec3 {
        val x1 = v.x * cy + v.z * sy
        val z1 = -v.x * sy + v.z * cy
        return Vec3(x1, v.y * cp - z1 * sp, v.y * sp + z1 * cp)
    }
}

/** Perspective scale of a point at depth [z] for a camera [distance] radii in front of the brain. */
internal fun perspective(z: Float, distance: Float): Float = distance / (distance + z)

/**
 * One neuron: where it sits ([position]), how large it is ([weight]), and the phase ([phase]) and
 * pace ([speed]) of its pulse. [seed] is its private 0..1 randomness, for beads and connections.
 */
internal class Node(val position: Vec3, val weight: Float, val phase: Float, val speed: Float, val seed: Float)

/**
 * One connection, between nodes [a] and [b]. A skeleton connection is always there, brightening as
 * thought passes through it; an [ephemeral] one forms and fades on its own slow cycle ([rate] the
 * pace, [seed] the offset). Signals cross it in [travel] seconds, one way or the other.
 */
internal class Edge(
    val a: Int,
    val b: Int,
    val ephemeral: Boolean,
    val seed: Float,
    val rate: Float,
    val travel: Float,
)

/** A tiny deterministic sequence (xorshift32), so the web is the same on every platform and run. */
private class Sequence(seed: Int) {
    private var state = seed

    fun next(): Float {
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        return (state ushr 8) / 16777216f
    }

    fun range(from: Float, to: Float): Float = from + (to - from) * next()
}

/**
 * The brain as a web of neurons: two hemispheres of a cerebrum with a fissure between them, and a
 * small cerebellum tucked behind and below; neurons joined to their nearest neighbours, with
 * longer connections that come and go. Thought ripples out from a slowly wandering origin in
 * waves, so the whole web lights and dims in pulses.
 */
internal object BrainWeb {
    private const val CEREBRUM_NODES = 64
    private const val CEREBELLUM_NODES = 14
    private const val CEREBRUM_X = 1.12f
    private const val CEREBRUM_Y = 0.82f
    private const val CEREBRUM_Z = 0.92f
    private const val FISSURE = 0.06f
    private const val NEIGHBOURS = 2
    private const val SKELETON_REACH = 0.8f
    private const val EPHEMERAL_COUNT = 44
    private const val EPHEMERAL_MIN = 0.55f
    private const val EPHEMERAL_MAX = 1.5f
    private const val WAVE_TRAINS = 3
    private const val WAVE_PERIOD = 2.8f
    private const val WAVE_REACH = 2.6f
    private const val WAVE_WIDTH = 0.16f
    private const val TWO_PI = (2f * PI).toFloat()

    val nodes: List<Node>
    val edges: List<Edge>

    init {
        val rand = Sequence(0xC0FFEE)
        nodes = buildNodes(rand)
        edges = buildEdges(rand)
    }

    /**
     * Where the thought is now: a slow loop through the middle of the brain, so waves bloom from
     * a different place each time, sweeping across the whole web.
     */
    fun rippleOrigin(t: Float) = Vec3(
        0.55f * sin(t * 0.13f),
        0.38f * sin(t * 0.19f + 2.1f),
        0.42f * sin(t * 0.11f + 4.7f),
    )

    /**
     * How strongly the ripple is passing [p] at [time]: the sum of [WAVE_TRAINS] wavefronts
     * expanding from the origin, each a soft band that thins as it travels.
     */
    fun excitement(p: Vec3, time: Float): Float {
        val origin = rippleOrigin(time)
        val dx = p.x - origin.x
        val dy = p.y - origin.y
        val dz = p.z - origin.z
        val d = sqrt(dx * dx + dy * dy + dz * dz)
        var e = 0f
        repeat(WAVE_TRAINS) { train ->
            val radius = ((time / WAVE_PERIOD - train.toFloat() / WAVE_TRAINS).mod(1f)) * WAVE_REACH
            val band = (d - radius) / WAVE_WIDTH
            e += exp(-band * band) * (1f - 0.85f * radius / WAVE_REACH)
        }
        return (e * 1.15f).coerceIn(0f, 1f)
    }

    /** The neuron's place, swaying a little as if floating in the mind that holds it. */
    fun sway(node: Node, t: Float): Vec3 {
        val p = node.position
        val s = 0.018f
        val a = t * (0.7f + 0.5f * node.speed)
        return Vec3(
            p.x + s * sin(a * 1.1f + node.phase * 3f),
            p.y + s * sin(a * 1.3f + node.phase * 5f + 1.7f),
            p.z + s * sin(a * 0.9f + node.phase * 7f + 3.4f),
        )
    }

    /** A point in the unit ball, kept more often the nearer it lies to the surface, like cortex. */
    private fun shellPoint(rand: Sequence): Vec3 {
        while (true) {
            val p = ballPoint(rand)
            val len = sqrt(p.x * p.x + p.y * p.y + p.z * p.z)
            if (len > 0.08f && rand.next() < 0.3f + 0.7f * len) return p
        }
    }

    private fun ballPoint(rand: Sequence): Vec3 {
        while (true) {
            val x = rand.range(-1f, 1f)
            val y = rand.range(-1f, 1f)
            val z = rand.range(-1f, 1f)
            if (x * x + y * y + z * z <= 1f) return Vec3(x, y, z)
        }
    }

    private fun buildNodes(rand: Sequence): List<Node> = buildList {
        repeat(CEREBRUM_NODES) {
            val p = shellPoint(rand)
            // Each half pushed a little from the midline, so the fissure reads between them.
            val x = (if (p.x < 0f) -1f else 1f) * (abs(p.x) * CEREBRUM_X + FISSURE)
            add(
                Node(
                    position = Vec3(x, p.y * CEREBRUM_Y, p.z * CEREBRUM_Z),
                    weight = rand.range(0.7f, 1.35f),
                    phase = rand.range(0f, TWO_PI),
                    speed = rand.range(0.7f, 1.8f),
                    seed = rand.next(),
                ),
            )
        }
        repeat(CEREBELLUM_NODES) {
            val p = shellPoint(rand)
            add(
                Node(
                    position = Vec3(p.x * 0.52f, p.y * 0.3f + 0.62f, p.z * 0.34f - 0.78f),
                    weight = rand.range(0.6f, 1.1f),
                    phase = rand.range(0f, TWO_PI),
                    speed = rand.range(1.1f, 2.2f),
                    seed = rand.next(),
                ),
            )
        }
    }

    private fun buildEdges(rand: Sequence): List<Edge> {
        val links = HashSet<Long>()
        val skeleton = mutableListOf<Edge>()
        for (i in nodes.indices) {
            nodes.indices
                .filter { it != i }
                .sortedBy { distance(nodes[i].position, nodes[it].position) }
                .take(NEIGHBOURS)
                .forEach { j ->
                    if (distance(nodes[i].position, nodes[j].position) > SKELETON_REACH) return@forEach
                    if (links.add(key(i, j))) {
                        skeleton += Edge(i, j, ephemeral = false, rand.next(), 0f, rand.range(0.3f, 0.6f))
                    }
                }
        }
        // Longer reaches, scattered evenly through every pair that spans them: the connections
        // that form and fade, joining distant parts of the brain for a while.
        val candidates = mutableListOf<IntArray>()
        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val d = distance(nodes[i].position, nodes[j].position)
                if (d in EPHEMERAL_MIN..EPHEMERAL_MAX && key(i, j) !in links) candidates += intArrayOf(i, j)
            }
        }
        val count = minOf(EPHEMERAL_COUNT, candidates.size)
        val ephemeral = (0 until count).map { k ->
            val pair = candidates[k * candidates.size / count]
            Edge(pair[0], pair[1], ephemeral = true, rand.next(), rand.range(0.16f, 0.38f), rand.range(0.35f, 0.7f))
        }
        return skeleton + ephemeral
    }

    private fun key(a: Int, b: Int): Long = (minOf(a, b).toLong() shl 32) or maxOf(a, b).toLong()

    private fun distance(p: Vec3, q: Vec3): Float {
        val dx = p.x - q.x
        val dy = p.y - q.y
        val dz = p.z - q.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}
