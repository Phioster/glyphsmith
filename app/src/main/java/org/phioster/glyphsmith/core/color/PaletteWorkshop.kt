package org.phioster.glyphsmith.core.color

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** A colour as people think about it: lightness 0..1, chroma (saturation) 0..~0.37, hue 0..360°. */
data class Lch(val l: Float, val c: Float, val h: Float)

/** OKLCH, the perceptual space the workshop edits in: equal steps of L look like equal steps. */
object Oklch {

    fun of(argb: Int): Lch {
        val r = lin(((argb shr 16) and 0xFF) / 255f)
        val g = lin(((argb shr 8) and 0xFF) / 255f)
        val b = lin((argb and 0xFF) / 255f)
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        val ll = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        val a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        val bb = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
        val h = Math.toDegrees(atan2(bb, a).toDouble()).toFloat()
        return Lch(ll, hypot(a, bb), if (h < 0) h + 360f else h)
    }

    /** The colour, with chroma pulled in until it exists on screen (hue and lightness kept). */
    fun toArgb(lch: Lch): Int {
        var c = lch.c.coerceAtLeast(0f)
        while (true) {
            val rgb = linear(lch.l.coerceIn(0f, 1f), c, lch.h)
            if (c <= 0f || rgb.all { it in -0.0005f..1.0005f }) return pack(rgb)
            c = max(0f, c - 0.004f)
        }
    }

    private fun linear(l: Float, c: Float, h: Float): FloatArray {
        val rad = Math.toRadians(h.toDouble())
        val a = c * cos(rad).toFloat()
        val b = c * sin(rad).toFloat()
        val l3 = (l + 0.3963377774f * a + 0.2158037573f * b).pow(3)
        val m3 = (l - 0.1055613458f * a - 0.0638541728f * b).pow(3)
        val s3 = (l - 0.0894841775f * a - 1.2914855480f * b).pow(3)
        return floatArrayOf(
            4.0767416621f * l3 - 3.3077115913f * m3 + 0.2309699292f * s3,
            -1.2684380046f * l3 + 2.6097574011f * m3 - 0.3413193965f * s3,
            -0.0041960863f * l3 - 0.7034186147f * m3 + 1.7076147010f * s3,
        )
    }

    private fun lin(c: Float) = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

    private fun enc(c: Float): Int {
        val v = c.coerceIn(0f, 1f)
        val s = if (v <= 0.0031308f) 12.92f * v else 1.055f * v.pow(1f / 2.4f) - 0.055f
        return (s * 255f).roundToInt().coerceIn(0, 255)
    }

    private fun pack(rgb: FloatArray) =
        (0xFF shl 24) or (enc(rgb[0]) shl 16) or (enc(rgb[1]) shl 8) or enc(rgb[2])
}

/** The five classic colour harmonies, as hue offsets from a base colour. */
enum class Harmony(val label: String, val offsets: List<Float>) {
    COMPLEMENTARY("complementary", listOf(0f, 180f)),
    SPLIT("split", listOf(0f, 150f, 210f)),
    TRIAD("triad", listOf(0f, 120f, 240f)),
    SQUARE("square", listOf(0f, 90f, 180f, 270f)),
    ANALOGOUS("analogous", listOf(-30f, 0f, 30f)),
}

/** A palette with its locks, kept together because every edit re-sorts both. */
data class Stops(val colors: List<Int>, val locks: List<Boolean>)

enum class GradientStyle(val label: String) { SMOOTH("smooth"), STEPS("steps"), SCREEN("screen") }

/**
 * Palette edits for the workshop. Every operation returns a new list sorted dark to light, because
 * that is the order a dither reads a palette in; locked stops keep their colour.
 */
object PaletteWorkshop {

    /** Lightness spread evenly between the darkest and the lightest colour; hue and saturation kept. */
    fun equalize(colors: List<Int>, locked: List<Boolean> = emptyList()): Stops {
        val sorted = sortedPairs(colors, locked)
        if (colors.size < 3) return stops(sorted)
        val lo = Oklch.of(sorted.first().first).l
        val hi = Oklch.of(sorted.last().first).l
        return stops(sorted.mapIndexed { i, (c, lock) ->
            if (lock || i == 0 || i == sorted.lastIndex) c to lock
            else Oklch.of(c).copy(l = lo + (hi - lo) * i / sorted.lastIndex).let(Oklch::toArgb) to false
        })
    }

    /** Every colour between the darkest and the lightest replaced by an even blend of the two. */
    fun ramp(colors: List<Int>, locked: List<Boolean> = emptyList()): Stops {
        val sorted = sortedPairs(colors, locked)
        if (colors.size < 3) return stops(sorted)
        val a = sorted.first().first
        val b = sorted.last().first
        return stops(sorted.mapIndexed { i, (c, lock) ->
            if (lock) c to lock else blend(a, b, i / sorted.lastIndex.toFloat()) to false
        })
    }

    /**
     * [count] colours from a harmony around [base]: each hue as a ladder of shades, the whole set
     * dark to light, closed by a near-black and a near-white so a dither has its extremes.
     */
    fun harmony(base: Int, kind: Harmony, count: Int): List<Int> {
        val n = count.coerceIn(2, 32)
        val b = Oklch.of(base)
        val chroma = max(0.06f, b.c)
        val inner = n - 2
        val out = mutableListOf(Oklch.toArgb(Lch(0.12f, 0.02f, b.h)))
        for (k in 0 until inner) {
            val hue = b.h + kind.offsets[k % kind.offsets.size]
            val t = if (inner == 1) 0.5f else k / (inner - 1f)
            val light = 0.25f + 0.62f * t
            val ch = chroma * (1f - 0.5f * kotlin.math.abs(t - 0.5f) * 2f * 0.6f)
            out += Oklch.toArgb(Lch(light, ch, wrap(hue)))
        }
        out += Oklch.toArgb(Lch(0.96f, 0.02f, b.h))
        return sorted(out)
    }

    /** A fresh palette: a random base colour and harmony; locked colours stay. */
    fun random(colors: List<Int>, locked: List<Boolean>, random: Random): Stops {
        val base = Oklch.toArgb(Lch(0.6f, 0.08f + random.nextFloat() * 0.1f, random.nextFloat() * 360f))
        val kind = Harmony.entries[random.nextInt(Harmony.entries.size)]
        val kept = colors.filterIndexed { i, _ -> locked.getOrElse(i) { false } }
        val fresh = harmony(base, kind, max(2, colors.size - kept.size))
        return stops((kept.map { it to true } + fresh.take(colors.size - kept.size).map { it to false })
            .sortedBy { Oklch.of(it.first).l })
    }

    /** One colour moved to a new hue and lightness on the plane, its saturation kept. */
    fun moved(color: Int, hue: Float, light: Float): Int =
        Oklch.toArgb(Oklch.of(color).copy(h = wrap(hue), l = light.coerceIn(0f, 1f)))

    /** A new colour where the plane was tapped, at a middling saturation. */
    fun added(hue: Float, light: Float): Int = Oklch.toArgb(Lch(light.coerceIn(0f, 1f), 0.12f, wrap(hue)))

    /** Dark to light, the order the palette is read in. */
    fun sorted(colors: List<Int>): List<Int> = colors.sortedBy { Oklch.of(it).l }

    /**
     * The palette as a strip [width]×[height] for export. SMOOTH blends in OKLab, STEPS shows each
     * colour as a band, SCREEN dithers between neighbours with a 4×4 Bayer screen.
     */
    fun gradient(colors: List<Int>, style: GradientStyle, width: Int, height: Int): IntArray {
        val out = IntArray(width * height)
        if (colors.isEmpty() || width <= 0 || height <= 0) return out
        val row = IntArray(width)
        val n = colors.size
        for (x in 0 until width) {
            val t = if (width == 1) 0f else x / (width - 1f) * (n - 1)
            val i = floor(t).toInt().coerceIn(0, max(0, n - 2))
            val u = t - i
            row[x] = when {
                n == 1 -> colors[0]
                style == GradientStyle.STEPS -> colors[(x * n / width).coerceIn(0, n - 1)]
                style == GradientStyle.SMOOTH -> blend(colors[i], colors[i + 1], u)
                else -> -1 // decided per pixel below
            }
        }
        for (y in 0 until height) for (x in 0 until width) {
            out[y * width + x] = if (style != GradientStyle.SCREEN || n == 1) row[x] else {
                val t = if (width == 1) 0f else x / (width - 1f) * (n - 1)
                val i = floor(t).toInt().coerceIn(0, n - 2)
                if (t - i > (BAYER[(y and 3) * 4 + (x and 3)] + 0.5f) / 16f) colors[i + 1] else colors[i]
            }
        }
        return out
    }

    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    private fun stops(pairs: List<Pair<Int, Boolean>>) = Stops(pairs.map { it.first }, pairs.map { it.second })

    private fun sortedPairs(colors: List<Int>, locked: List<Boolean>) =
        colors.mapIndexed { i, c -> c to locked.getOrElse(i) { false } }.sortedBy { Oklch.of(it.first).l }

    private fun wrap(h: Float) = ((h % 360f) + 360f) % 360f

    /** A blend in OKLab, so the middle of two colours does not go muddy. */
    private fun blend(a: Int, b: Int, t: Float): Int {
        val p = Oklch.of(a)
        val q = Oklch.of(b)
        fun ab(x: Lch) = floatArrayOf(
            x.c * cos(Math.toRadians(x.h.toDouble())).toFloat(),
            x.c * sin(Math.toRadians(x.h.toDouble())).toFloat(),
        )
        val pa = ab(p)
        val qa = ab(q)
        val ca = pa[0] + (qa[0] - pa[0]) * t
        val cb = pa[1] + (qa[1] - pa[1]) * t
        val h = Math.toDegrees(atan2(cb, ca).toDouble()).toFloat()
        return Oklch.toArgb(Lch(p.l + (q.l - p.l) * t, hypot(ca, cb), if (h < 0) h + 360f else h))
    }
}
