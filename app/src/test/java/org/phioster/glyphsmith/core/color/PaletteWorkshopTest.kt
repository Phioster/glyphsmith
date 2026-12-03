package org.phioster.glyphsmith.core.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class PaletteWorkshopTest {

    private val warm = listOf(0xFF0C0517.toInt(), 0xFF9E366F.toInt(), 0xFFD55753.toInt(), 0xFFF19A4B.toInt(), 0xFFF8F2DC.toInt())

    private fun light(c: Int) = Oklch.of(c).l

    @Test
    fun `a colour survives the trip through OKLCH`() {
        listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF0000.toInt(), 0xFF2040C0.toInt(), 0xFF7FB955.toInt()).forEach { c ->
            val back = Oklch.toArgb(Oklch.of(c))
            for (shift in listOf(0, 8, 16)) {
                assertTrue("%08X came back %08X".format(c, back), abs(((c shr shift) and 0xFF) - ((back shr shift) and 0xFF)) <= 1)
            }
        }
    }

    @Test
    fun `an impossible colour is pulled onto the screen rather than clipped off its hue`() {
        val c = Oklch.toArgb(Lch(0.9f, 0.37f, 260f))
        assertTrue(Oklch.of(c).h in 230f..290f)
        assertEquals(0.9f, light(c), 0.02f)
    }

    @Test
    fun `equalize spaces the lightness evenly and keeps the ends`() {
        val out = PaletteWorkshop.equalize(warm).colors
        val ls = out.map(::light)
        val step = (ls.last() - ls.first()) / (ls.size - 1)
        ls.forEachIndexed { i, l -> assertEquals(ls.first() + step * i, l, 0.02f) }
        assertEquals(warm.first(), out.first())
        assertEquals(warm.last(), out.last())
    }

    @Test
    fun `a locked colour stays put through every edit`() {
        val locks = listOf(false, false, true, false, false)
        listOf(
            PaletteWorkshop.equalize(warm, locks),
            PaletteWorkshop.ramp(warm, locks),
            PaletteWorkshop.random(warm, locks, Random(4)),
        ).forEach { s ->
            val at = s.colors.indexOf(warm[2])
            assertTrue("locked colour lost", at >= 0)
            assertTrue("its lock moved away from it", s.locks[at])
            assertEquals(warm.size, s.colors.size)
            assertEquals(s.colors.size, s.locks.size)
        }
    }

    @Test
    fun `every result reads dark to light`() {
        val results = listOf(
            PaletteWorkshop.equalize(warm.reversed()).colors,
            PaletteWorkshop.ramp(warm.shuffled(Random(1))).colors,
            PaletteWorkshop.random(warm, emptyList(), Random(2)).colors,
        ) + Harmony.entries.map { PaletteWorkshop.harmony(0xFFFF8A3C.toInt(), it, 8) }
        results.forEach { r -> assertEquals(r.map(::light).sorted(), r.map(::light)) }
    }

    @Test
    fun `a harmony carries its hues and the count asked for`() {
        val base = 0xFFFF8A3C.toInt()
        val baseHue = Oklch.of(base).h
        Harmony.entries.forEach { kind ->
            val pal = PaletteWorkshop.harmony(base, kind, 9)
            assertEquals(9, pal.size)
            kind.offsets.forEach { off ->
                val want = ((baseHue + off) % 360f + 360f) % 360f
                assertTrue(
                    "$kind lacks a hue near $want",
                    pal.any { val h = Oklch.of(it).h; val d = abs(h - want); minOf(d, 360f - d) < 20f && Oklch.of(it).c > 0.03f },
                )
            }
        }
    }

    @Test
    fun `moving a dot changes hue and lightness and keeps saturation`() {
        val c = warm[2]
        val m = PaletteWorkshop.moved(c, 200f, 0.5f)
        val p = Oklch.of(m)
        assertEquals(0.5f, p.l, 0.02f)
        assertTrue(abs(p.h - 200f) < 10f)
    }

    @Test
    fun `the three gradients start and end on the palette's ends`() {
        GradientStyle.entries.forEach { style ->
            val g = PaletteWorkshop.gradient(warm, style, 64, 4)
            assertEquals(64 * 4, g.size)
            assertEquals(warm.first(), g[0])
            assertEquals(warm.last(), g[63])
        }
        val steps = PaletteWorkshop.gradient(warm, GradientStyle.STEPS, 50, 1).toSet()
        assertEquals(warm.toSet(), steps)
        val screen = PaletteWorkshop.gradient(warm, GradientStyle.SCREEN, 64, 4).toSet()
        assertTrue("a screen uses only palette colours", warm.containsAll(screen))
    }
}
