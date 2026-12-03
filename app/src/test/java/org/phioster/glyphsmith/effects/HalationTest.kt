package org.phioster.glyphsmith.effects

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.phioster.glyphsmith.core.image.Pixels

class HalationTest {

    /** Black with one white square in the middle: a lamp in the dark. */
    private fun lamp(size: Int = 200): Pixels {
        val data = IntArray(size * size) { 0xFF000000.toInt() }
        for (y in size * 2 / 5 until size * 3 / 5) for (x in size * 2 / 5 until size * 3 / 5) data[y * size + x] = 0xFFFFFFFF.toInt()
        return Pixels(data, size, size)
    }

    private val on = HalationParams(enabled = true)

    @Test
    fun `switched off it leaves the picture alone`() {
        val before = lamp().data.copyOf()
        assertArrayEquals(before, Halation.apply(lamp(), HalationParams()).data)
    }

    @Test
    fun `a picture with nothing bright in it does not halate`() {
        val grey = Pixels(IntArray(100 * 100) { 0xFF404040.toInt() }, 100, 100)
        assertArrayEquals(IntArray(100 * 100) { 0xFF404040.toInt() }, Halation.apply(grey, on).data)
    }

    @Test
    fun `the dark round a lamp turns red-orange and the lamp stays white`() {
        val out = Halation.apply(lamp(), on)
        val beside = out.data[100 * 200 + 75]
        assertTrue("red beside the lamp", PixelOps.redOf(beside) > 40)
        assertTrue("redder than it is blue", PixelOps.redOf(beside) > PixelOps.blueOf(beside) * 2)
        assertEquals(0xFFFFFFFF.toInt(), out.data[100 * 200 + 100])
        assertEquals("far corner untouched", 0xFF000000.toInt(), out.data[0])
    }

    @Test
    fun `it only ever brightens`() {
        val before = lamp().data.copyOf()
        val out = Halation.apply(lamp(), on).data
        for (i in before.indices) {
            assertTrue(PixelOps.redOf(out[i]) >= PixelOps.redOf(before[i]))
            assertTrue(PixelOps.greenOf(out[i]) >= PixelOps.greenOf(before[i]))
        }
    }

    @Test
    fun `preview and export halate alike, as the reach is a share of the width`() {
        val small = Halation.apply(lamp(200), on)
        val large = Halation.apply(lamp(800), on)
        val a = PixelOps.redOf(small.data[100 * 200 + 75])
        val b = PixelOps.redOf(large.data[400 * 800 + 300])
        assertTrue("$a vs $b", kotlin.math.abs(a - b) < 25)
    }
}
