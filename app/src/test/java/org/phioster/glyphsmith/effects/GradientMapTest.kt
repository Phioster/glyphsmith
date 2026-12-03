package org.phioster.glyphsmith.effects

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.phioster.glyphsmith.core.image.Pixels

class GradientMapTest {

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val navy = 0xFF0B1A3A.toInt()
    private val orange = 0xFFFF8A3D.toInt()
    private val duo = GradientMapParams(enabled = true, colors = listOf(navy, orange))

    private fun picture() = Pixels(intArrayOf(black, white, 0xFF808080.toInt(), 0x80000000.toInt()), 4, 1)

    @Test
    fun `switched off it leaves the picture alone`() {
        assertArrayEquals(picture().data, GradientMap.apply(picture(), GradientMapParams()).data)
    }

    @Test
    fun `black takes the first colour and white the last`() {
        val out = GradientMap.apply(picture(), duo).data
        assertEquals(navy, out[0])
        assertEquals(orange, out[1])
    }

    @Test
    fun `reversed swaps the ends`() {
        val out = GradientMap.apply(picture(), duo.copy(reversed = true)).data
        assertEquals(orange, out[0])
        assertEquals(navy, out[1])
    }

    @Test
    fun `stepped gives only the colours themselves`() {
        val out = GradientMap.apply(picture(), duo.copy(stepped = true)).data
        out.forEach { assert((it or 0xFF000000.toInt()) == navy || (it or 0xFF000000.toInt()) == orange) }
    }

    @Test
    fun `amount nought changes nothing and alpha is kept`() {
        assertArrayEquals(picture().data, GradientMap.apply(picture(), duo.copy(amount = 0)).data)
        assertEquals(0x80, PixelOps.alphaOf(GradientMap.apply(picture(), duo).data[3]))
    }
}
