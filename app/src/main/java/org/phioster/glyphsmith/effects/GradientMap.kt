package org.phioster.glyphsmith.effects

import kotlinx.serialization.Serializable
import org.phioster.glyphsmith.core.color.GradientStyle
import org.phioster.glyphsmith.core.color.PaletteWorkshop
import org.phioster.glyphsmith.core.image.Pixels
import org.phioster.glyphsmith.core.pipeline.RowParallel

/**
 * Gradient map: the picture's brightness, dark to light, laid onto a run of colours. The colours
 * live in the params rather than being read from the palette at render time, so a preset carries
 * its own gradient and does not change when somebody edits their palette later.
 */
@Serializable
data class GradientMapParams(
    val enabled: Boolean = false,
    /** Dark to light; at least two. */
    val colors: List<Int> = DEFAULT_COLORS,
    /** Bands instead of a smooth blend. */
    val stepped: Boolean = false,
    /** Light parts take the dark end. */
    val reversed: Boolean = false,
    /** 0..100 — how far the picture goes over to the gradient. */
    val amount: Int = 100,
) {
    companion object {
        val DEFAULT_COLORS: List<Int> = listOf(0xFF140A2E.toInt(), 0xFF6A1F6E.toInt(), 0xFFE0506A.toInt(), 0xFFFFD39A.toInt())
    }
}

object GradientMap {

    /** Where the chain reaches this pass, and what switches it on. See [EffectPass]. */
    val pass = EffectPass(
        EffectStack::gradientMap,
        { copy(gradientMap = it) },
        GradientMapParams::enabled,
        randomise = { roll -> copy(enabled = true, reversed = roll.random.nextInt(4) == 0, amount = roll.random.nextInt(60, 101)) },
    ) { pixels, params, _ -> apply(pixels, params) }

    fun apply(source: Pixels, params: GradientMapParams): Pixels {
        if (!params.enabled || params.amount <= 0 || params.colors.size < 2) return source
        // One colour per brightness level, built by the workshop's own gradient so the two agree.
        val lut = PaletteWorkshop.gradient(
            params.colors,
            if (params.stepped) GradientStyle.STEPS else GradientStyle.SMOOTH,
            LEVELS, 1,
        )
        if (params.reversed) lut.reverse()
        val t = params.amount.coerceIn(0, 100) / 100f
        val data = source.data
        RowParallel.rows(source.height) { band ->
            for (y in band) for (x in 0 until source.width) {
                val i = y * source.width + x
                val p = data[i]
                val level = (PixelOps.luminance(p) * (LEVELS - 1) + 0.5f).toInt().coerceIn(0, LEVELS - 1)
                val m = lut[level]
                data[i] = PixelOps.argb(
                    PixelOps.alphaOf(p),
                    mix(PixelOps.redOf(p), PixelOps.redOf(m), t),
                    mix(PixelOps.greenOf(p), PixelOps.greenOf(m), t),
                    mix(PixelOps.blueOf(p), PixelOps.blueOf(m), t),
                )
            }
        }
        return source
    }

    private const val LEVELS = 256

    private fun mix(a: Int, b: Int, t: Float): Int = (a + (b - a) * t + 0.5f).toInt().coerceIn(0, 255)
}
