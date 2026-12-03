package org.phioster.glyphsmith.effects

import kotlinx.serialization.Serializable
import org.phioster.glyphsmith.core.image.Pixels
import org.phioster.glyphsmith.core.pipeline.RowParallel
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Halation: the warm fringe film gets round its brightest parts, where light passed through the
 * emulsion, bounced off the back of the film and came back in red.
 *
 * Unlike a glow it sits round a light rather than on it: a wide blur of the highlights minus a
 * tight one, so a lamp keeps its white core and gains a red-orange rim that spreads into the dark.
 */
@Serializable
data class HalationParams(
    val enabled: Boolean = false,
    /** 0..100 — how bright a spot has to be before it halates. */
    val threshold: Int = 55,
    /** 0..100 — how far the fringe spreads, as a share of the picture's width. */
    val radius: Int = 30,
    /** 0..300 — how strong the fringe is. */
    val strength: Int = 120,
    /** The fringe's colour; film's own is a red-orange. */
    val color: Int = DEFAULT_COLOR,
) {
    companion object {
        const val DEFAULT_COLOR: Int = 0xFFFF4A1C.toInt()
    }
}

object Halation {

    /** Where the chain reaches this pass, and what switches it on. See [EffectPass]. */
    val pass = EffectPass(
        EffectStack::halation,
        { copy(halation = it) },
        HalationParams::enabled,
        randomise = { roll -> copy(enabled = true, radius = roll.random.nextInt(15, 60), strength = roll.random.nextInt(70, 180)) },
    ) { pixels, params, _ -> apply(pixels, params) }

    /** Longest edge of the buffer the blurs run on; the fringe is soft, so this loses nothing. */
    private const val WORK_MAX_SIDE = 360

    /** The share of the tight blur taken away from the wide one: the core stays white. */
    private const val CORE = 0.5f

    fun apply(source: Pixels, params: HalationParams): Pixels {
        if (!params.enabled || params.strength <= 0 || params.radius <= 0) return source
        val w = source.width
        val h = source.height
        val scale = min(1f, WORK_MAX_SIDE.toFloat() / max(w, h))
        val sw = max(1, (w * scale).roundToInt())
        val sh = max(1, (h * scale).roundToInt())

        // The highlights, sampled down by hand (no Bitmap, so it runs anywhere), with a soft knee
        // so the fringe does not switch on at a hard edge.
        val knee = params.threshold.coerceIn(0, 100) / 100f
        val mask = FloatArray(sw * sh) { i ->
            val x = min(w - 1, ((i % sw + 0.5f) * w / sw).toInt())
            val y = min(h - 1, ((i / sw + 0.5f) * h / sh).toInt())
            ((PixelOps.luminance(source.data[y * w + x]) - knee) / max(0.02f, 1f - knee)).coerceIn(0f, 1f)
        }

        // Lengths as a share of the width, so preview and export halate the same.
        val wide = max(1, (params.radius.coerceIn(0, 100) / 100f * 0.09f * sw).roundToInt())
        val tight = max(1, wide / 4)
        val far = boxBlur(boxBlur(mask, sw, sh, wide), sw, sh, wide)
        val near = boxBlur(mask, sw, sh, tight)
        val fringe = FloatArray(sw * sh) { max(0f, far[it] - near[it] * CORE) }

        val gain = params.strength.coerceIn(0, 300) / 100f * 3.5f
        val cr = PixelOps.redOf(params.color)
        val cg = PixelOps.greenOf(params.color)
        val cb = PixelOps.blueOf(params.color)
        val data = source.data
        RowParallel.rows(h) { band ->
            for (y in band) {
                val fy = ((y + 0.5f) * sh / h - 0.5f).coerceIn(0f, sh - 1f)
                for (x in 0 until w) {
                    val fx = ((x + 0.5f) * sw / w - 0.5f).coerceIn(0f, sw - 1f)
                    val f = (sample(fringe, sw, sh, fx, fy) * gain).coerceIn(0f, 1f)
                    if (f <= 0f) continue
                    val p = data[y * w + x]
                    // Screened: it lights the dark round a lamp and cannot darken anything.
                    val r = screen(PixelOps.redOf(p), cr, f)
                    val g = screen(PixelOps.greenOf(p), cg, f)
                    val b = screen(PixelOps.blueOf(p), cb, f)
                    data[y * w + x] = PixelOps.argb(PixelOps.alphaOf(p), r, g, b)
                }
            }
        }
        return source
    }

    private fun screen(base: Int, light: Int, amount: Float): Int =
        (base + (255 - base) * (light / 255f) * amount).roundToInt().coerceIn(0, 255)

    private fun sample(field: FloatArray, w: Int, h: Int, x: Float, y: Float): Float {
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val tx = x - x0
        val ty = y - y0
        val top = field[y0 * w + x0] * (1 - tx) + field[y0 * w + x1] * tx
        val bottom = field[y1 * w + x0] * (1 - tx) + field[y1 * w + x1] * tx
        return top * (1 - ty) + bottom * ty
    }

    /** Separable box blur with running sums; edges are held, so the frame does not darken the fringe. */
    private fun boxBlur(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val mid = FloatArray(src.size)
        val n = 2 * r + 1
        for (y in 0 until h) {
            var sum = 0f
            for (k in -r..r) sum += src[y * w + k.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                mid[y * w + x] = sum / n
                sum += src[y * w + (x + r + 1).coerceAtMost(w - 1)] - src[y * w + (x - r).coerceAtLeast(0)]
            }
        }
        val out = FloatArray(src.size)
        for (x in 0 until w) {
            var sum = 0f
            for (k in -r..r) sum += mid[k.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum / n
                sum += mid[(y + r + 1).coerceAtMost(h - 1) * w + x] - mid[(y - r).coerceAtLeast(0) * w + x]
            }
        }
        return out
    }
}
