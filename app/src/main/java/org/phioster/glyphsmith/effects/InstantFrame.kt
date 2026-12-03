package org.phioster.glyphsmith.effects

import kotlinx.serialization.Serializable
import org.phioster.glyphsmith.core.image.Pixels
import org.phioster.glyphsmith.core.pipeline.RowParallel
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * An instant-film card round the picture: narrow paper at the sides and top, a wide strip at the
 * bottom. The picture keeps its size and is fitted into the window, cropped to fill it, so the
 * frame never changes the export dimensions. Flaresmith draws the same card.
 */
@Serializable
data class InstantFrameParams(
    val enabled: Boolean = false,
    /** 0..20 — the sides and top, as a share of the width. */
    val border: Int = 5,
    /** 0..40 — the strip at the bottom, as a share of the width. */
    val bottom: Int = 20,
    val color: Int = DEFAULT_COLOR,
) {
    companion object {
        const val DEFAULT_COLOR: Int = 0xFFF2EEE4.toInt()
    }
}

object InstantFrame {

    /** Where the chain reaches this pass, and what switches it on. See [EffectPass]. */
    val pass = EffectPass(
        EffectStack::instantFrame,
        { copy(instantFrame = it) },
        InstantFrameParams::enabled,
        randomise = { roll -> copy(enabled = true, bottom = roll.random.nextInt(14, 27)) },
    ) { pixels, params, _ -> apply(pixels, params) }

    fun apply(source: Pixels, params: InstantFrameParams): Pixels {
        if (!params.enabled) return source
        val w = source.width
        val h = source.height
        val side = (w * params.border.coerceIn(0, 20) / 100f).roundToInt()
        val foot = (w * params.bottom.coerceIn(0, 40) / 100f).roundToInt()
        val ww = w - 2 * side
        val wh = h - side - foot
        if (ww < 2 || wh < 2) return source
        // Cover the window: scale the picture until it fills it, and take the middle.
        val scale = max(ww / w.toFloat(), wh / h.toFloat())
        val ox = (w * scale - ww) / 2f
        val oy = (h * scale - wh) / 2f
        val src = source.data.copyOf()
        val data = source.data
        val paper = params.color or (0xFF shl 24)
        RowParallel.rows(h) { band ->
            for (y in band) for (x in 0 until w) {
                val i = y * w + x
                val wx = x - side
                val wy = y - side
                data[i] = if (wx < 0 || wy < 0 || wx >= ww || wy >= wh) {
                    paper
                } else {
                    val sx = min(w - 1, ((wx + 0.5f + ox) / scale).toInt())
                    val sy = min(h - 1, ((wy + 0.5f + oy) / scale).toInt())
                    src[sy * w + sx]
                }
            }
        }
        return source
    }
}
