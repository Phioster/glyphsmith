package org.phioster.glyphsmith.effects

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.phioster.glyphsmith.core.image.Pixels

class InstantFrameTest {

    private val red = 0xFFFF0000.toInt()
    private fun picture() = Pixels(IntArray(100 * 120) { red }, 100, 120)
    private val on = InstantFrameParams(enabled = true)

    @Test
    fun `switched off it leaves the picture alone`() {
        assertArrayEquals(picture().data, InstantFrame.apply(picture(), InstantFrameParams()).data)
    }

    @Test
    fun `paper round the edge, the picture in the window, the size kept`() {
        val out = InstantFrame.apply(picture(), on)
        assertEquals(100, out.width)
        assertEquals(120, out.height)
        assertEquals("top left is paper", InstantFrameParams.DEFAULT_COLOR, out.data[0])
        assertEquals("bottom strip is paper", InstantFrameParams.DEFAULT_COLOR, out.data[110 * 100 + 50])
        assertEquals("the middle is the picture", red, out.data[50 * 100 + 50])
    }

    @Test
    fun `the bottom strip is wider than the sides`() {
        val out = InstantFrame.apply(picture(), on).data
        val sides = (0 until 100).takeWhile { out[50 * 100 + it] != red }.size
        val foot = (119 downTo 0).takeWhile { out[it * 100 + 50] != red }.size
        assertEquals(5, sides)
        assertEquals(20, foot)
    }
}
