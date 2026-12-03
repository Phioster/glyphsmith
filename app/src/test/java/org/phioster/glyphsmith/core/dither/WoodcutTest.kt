package org.phioster.glyphsmith.core.dither

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WoodcutTest {

    private val cols = 64
    private val rows = 48
    private val woodcuts = DitherMode.entries.filter { it.category == DitherCategory.WOODCUT }

    /** Dark on the left, bright on the right, with a bright disc in the dark half for edges. */
    private fun picture() = FloatArray(cols * rows) { i ->
        val x = i % cols
        val y = i / cols
        val dx = x - 16
        val dy = y - 24
        if (dx * dx + dy * dy < 100) 0.9f else x / (cols - 1f)
    }

    private fun cut(mode: DitherMode, levels: Int = 2, options: PatternOptions = PatternOptions(period = 4)) =
        Woodcut.quantise(mode, picture(), cols, rows, levels, options)

    @Test
    fun `there are five woodcut styles and all resolve up front`() {
        assertEquals(5, woodcuts.size)
        woodcuts.forEach { assertTrue("$it must be precomputed", Dither.isPrecomputed(it)) }
    }

    @Test
    fun `every cut fills the grid and stays in range`() {
        woodcuts.forEach { mode ->
            for (levels in listOf(2, 5)) {
                val out = cut(mode, levels)
                assertEquals(cols * rows, out.size)
                assertTrue("$mode left the range", out.all { it in 0 until levels })
            }
        }
    }

    /** The point of a cut: more ink where the picture is dark than where it is bright. */
    @Test
    fun `dark areas carry more ink than bright ones`() {
        woodcuts.forEach { mode ->
            val out = cut(mode)
            var darkInk = 0
            var brightInk = 0
            for (y in 0 until rows) {
                for (x in 32 until 40) if (out[y * cols + x - 30] == 0) darkInk++
                for (x in 56 until 64) if (out[y * cols + x] == 0) brightInk++
            }
            assertTrue("$mode: dark $darkInk, bright $brightInk", darkInk > brightInk)
        }
    }

    @Test
    fun `line spacing and weight change the cut`() {
        woodcuts.forEach { mode ->
            val base = cut(mode).toList()
            assertNotEquals("$mode ignores spacing", base, cut(mode, options = PatternOptions(period = 7)).toList())
        }
        val thin = cut(DitherMode.WOODCUT_PARALLEL, options = PatternOptions(period = 4, density = 10))
        val thick = cut(DitherMode.WOODCUT_PARALLEL, options = PatternOptions(period = 4, density = 90))
        assertTrue(thick.count { it == 0 } > thin.count { it == 0 })
    }

    @Test
    fun `a cut cell keeps its tone when there are more levels`() {
        val out = cut(DitherMode.WOODCUT_OUTLINE, levels = 5)
        assertTrue(out.toSet().size > 2)
    }

    @Test
    fun `the same picture cuts the same way twice`() {
        woodcuts.forEach { assertEquals(cut(it).toList(), cut(it).toList()) }
    }
}
