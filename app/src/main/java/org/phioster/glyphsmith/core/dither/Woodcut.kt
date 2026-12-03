package org.phioster.glyphsmith.core.dither

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Woodcut: the picture carved as lines, the way a block is cut with a knife.
 *
 * Each style needs the neighbourhood (a softened picture, its edges), so all of them resolve the
 * whole grid at once. A cell is either ink (index 0, the uncut block) or cut; a cut cell keeps
 * its own tone, so with more than two levels the cuts are brighter where the photo is bright.
 *
 * Shared controls: period = line spacing in cells, angle = direction of the cut, density = line
 * weight (50 is neutral), phase moves the lines.
 */
object Woodcut {

    fun quantise(
        mode: DitherMode,
        luma: FloatArray,
        cols: Int,
        rows: Int,
        levels: Int,
        options: PatternOptions,
    ): IntArray {
        val out = IntArray(cols * rows)
        if (levels <= 1 || cols == 0 || rows == 0) return out
        val lum = stretched(luma)
        val cut = when (mode) {
            DitherMode.WOODCUT_PARALLEL -> parallel(lum, cols, rows, options)
            DitherMode.WOODCUT_CONTOUR -> contour(lum, cols, rows, options)
            DitherMode.WOODCUT_CROSSHATCH -> crosshatch(lum, cols, rows, options)
            DitherMode.WOODCUT_OUTLINE -> outline(lum, cols, rows, options)
            DitherMode.WOODCUT_BLOCK -> block(lum, cols, rows, options)
            else -> error("$mode is not a woodcut")
        }
        for (i in out.indices) {
            if (cut[i]) out[i] = max(1, Dither.quantise(luma[i], levels))
        }
        return out
    }

    // --- the five cuts ------------------------------------------------------------------------

    /** Straight cuts that swell with the form: brightness bends them, darkness widens them. */
    private fun parallel(lum: FloatArray, cols: Int, rows: Int, o: PatternOptions): BooleanArray {
        val p = period(o)
        val soft = blur(lum, cols, rows, p * 0.85f)
        val w = weight(o)
        return frame(cols, rows, o.angle) { i, _, across ->
            val dark = 1f - lum[i]
            val u = (across + soft[i] * p * 1.3f) / p + o.phase
            !(line(u) < 0.5f * dark.pow(0.9f) * w)
        }
    }

    /** Cuts that run around the shapes, along lines of equal brightness. */
    private fun contour(lum: FloatArray, cols: Int, rows: Int, o: PatternOptions): BooleanArray {
        val p = period(o)
        val soft = blur(lum, cols, rows, p * 0.7f)
        val w = weight(o)
        return frame(cols, rows, o.angle) { i, _, across ->
            val dark = 1f - lum[i]
            val u = soft[i] * 7f + across / (p * 20f) + o.phase
            val ink = line(u) < (0.12f + 0.36f * dark.pow(1.2f)) * w || dark > 0.88f
            !ink
        }
    }

    /** Up to four sets of cuts, each laid only where the picture is dark enough for it. */
    private fun crosshatch(lum: FloatArray, cols: Int, rows: Int, o: PatternOptions): BooleanArray {
        val p = period(o)
        val w = weight(o)
        val cut = BooleanArray(cols * rows) { true }
        for ((turn, start) in HATCHES) {
            val r = (o.angle + turn) * PI / 180.0
            val c = cos(r).toFloat()
            val s = sin(r).toFloat()
            for (y in 0 until rows) for (x in 0 until cols) {
                val i = y * cols + x
                val dark = 1f - lum[i]
                if (dark <= start) continue
                val width = ((dark - start) * 1.4f).coerceIn(0f, 0.32f) * w + 0.06f
                if (line((x * c + y * s) / p + o.phase) < width) cut[i] = false
            }
        }
        return cut
    }

    /** White-line cut: a black block, the knife carving the edges and the brightest faces. */
    private fun outline(lum: FloatArray, cols: Int, rows: Int, o: PatternOptions): BooleanArray {
        val p = period(o)
        val soft = blur(lum, cols, rows, max(1f, p * 0.2f))
        val edge = edges(soft, cols, rows)
        val w = weight(o)
        val limit = 0.28f * (2f - w)
        val carved = BooleanArray(cols * rows) { edge[it] > limit }
        val grown = carved.copyOf()
        for (y in 0 until rows) for (x in 0 until cols) {
            if (!carved[y * cols + x]) continue
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx
                val ny = y + dy
                if (nx in 0 until cols && ny in 0 until rows) grown[ny * cols + nx] = true
            }
        }
        return frame(cols, rows, o.angle) { i, along, across ->
            val l = lum[i]
            val shade = l > 0.62f && line((across + along * 0.25f) / p + o.phase) < (l - 0.62f) * 1.3f * w
            grown[i] || shade || l > 0.9f
        }
    }

    /** Three flat tones; the middle one chiselled in short strokes. */
    private fun block(lum: FloatArray, cols: Int, rows: Int, o: PatternOptions): BooleanArray {
        val p = period(o)
        val soft = blur(lum, cols, rows, p * 0.35f)
        val w = weight(o)
        return frame(cols, rows, o.angle) { i, along, across ->
            val g = soft[i] + (fibre(i) - 0.5f) * 0.05f
            val seg = Math.floorMod((floor(across / (p * 1.6f)) + floor(along / p) * 7f).toInt(), 3)
            val u = (along + seg * 2.3f) / p + o.phase
            val mid = g > 0.33f && g < 0.66f
            val ink = g <= 0.33f || (mid && line(u) < (0.18f + (0.66f - g) * 0.6f) * w)
            !ink
        }
    }

    // --- helpers ------------------------------------------------------------------------------

    private val HATCHES = listOf(45 to 0.25f, -45 to 0.5f, 0 to 0.72f, 90 to 0.86f)

    private fun period(o: PatternOptions) = o.period.coerceAtLeast(2).toFloat()

    /** density 0..100 as a multiplier on line width, 1 at the default 50. */
    private fun weight(o: PatternOptions) = 0.5f + o.density.coerceIn(0, 100) / 100f

    /** Distance from the nearest line centre, 0..0.5 of a period. */
    private fun line(u: Float) = abs(u - u.roundToInt())

    /** Visits every cell with its coordinates turned into the cut's direction. */
    private inline fun frame(
        cols: Int,
        rows: Int,
        angle: Int,
        cell: (i: Int, along: Float, across: Float) -> Boolean,
    ): BooleanArray {
        val r = angle * PI / 180.0
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return BooleanArray(cols * rows) { i ->
            val x = (i % cols).toFloat()
            val y = (i / cols).toFloat()
            cell(i, x * c + y * s, -x * s + y * c)
        }
    }

    /** Darkest 2 % to black, brightest 2 % to white, so a dim photo still cuts cleanly. */
    private fun stretched(luma: FloatArray): FloatArray {
        val sorted = luma.copyOf().also { it.sort() }
        val lo = sorted[(sorted.size * 0.02f).toInt()]
        val hi = sorted[min(sorted.size - 1, (sorted.size * 0.98f).toInt())]
        val span = max(1e-3f, hi - lo)
        return FloatArray(luma.size) { ((luma[it] - lo) / span).coerceIn(0f, 1f) }
    }

    /** Fixed noise per cell, the wood's own grain. */
    private fun fibre(i: Int): Float {
        var h = i * -0x61c88647
        h = h xor (h ushr 15)
        h *= 0x2c1b3c6d
        h = h xor (h ushr 12)
        return (h ushr 8) / 16777216f
    }

    /** Edge strength (Sobel) between the typical cell (0) and the strongest 1 % (1); an even ramp has no edges. */
    private fun edges(g: FloatArray, cols: Int, rows: Int): FloatArray {
        fun at(x: Int, y: Int) = g[y.coerceIn(0, rows - 1) * cols + x.coerceIn(0, cols - 1)]
        val e = FloatArray(cols * rows)
        for (y in 0 until rows) for (x in 0 until cols) {
            val gx = at(x + 1, y - 1) + 2 * at(x + 1, y) + at(x + 1, y + 1) -
                at(x - 1, y - 1) - 2 * at(x - 1, y) - at(x - 1, y + 1)
            val gy = at(x - 1, y + 1) + 2 * at(x, y + 1) + at(x + 1, y + 1) -
                at(x - 1, y - 1) - 2 * at(x, y - 1) - at(x + 1, y - 1)
            e[y * cols + x] = sqrt(gx * gx + gy * gy)
        }
        val sorted = e.copyOf().also { it.sort() }
        val floor = sorted[sorted.size / 2]
        val top = max(floor + 1e-4f, sorted[min(sorted.size - 1, (sorted.size * 0.99f).toInt())])
        for (i in e.indices) e[i] = ((e[i] - floor) / (top - floor)).coerceAtLeast(0f)
        return e
    }

    /** Three box passes, close to a Gaussian of [sigma] cells. */
    private fun blur(src: FloatArray, cols: Int, rows: Int, sigma: Float): FloatArray {
        val radius = (sigma * 0.9f).roundToInt()
        if (radius < 1) return src
        var a = src.copyOf()
        var b = FloatArray(src.size)
        repeat(3) {
            box(a, b, cols, rows, radius, horizontal = true)
            box(b, a, cols, rows, radius, horizontal = false)
        }
        return a
    }

    private fun box(from: FloatArray, to: FloatArray, cols: Int, rows: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) rows else cols
        val len = if (horizontal) cols else rows
        for (l in 0 until lines) {
            fun idx(k: Int): Int {
                val c = k.coerceIn(0, len - 1)
                return if (horizontal) l * cols + c else c * cols + l
            }
            var sum = 0f
            for (k in -r..r) sum += from[idx(k)]
            val n = 2 * r + 1
            for (k in 0 until len) {
                to[idx(k)] = sum / n
                sum += from[idx(k + r + 1)] - from[idx(k - r)]
            }
        }
    }
}
