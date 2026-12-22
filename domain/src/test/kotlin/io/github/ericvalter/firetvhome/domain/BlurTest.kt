package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun `cor uniforme nao muda`() {
        val pixels = IntArray(12) { 0xFF336699.toInt() }
        Blur.apply(pixels, 4, 3, radius = 2)
        assertArrayEquals(IntArray(12) { 0xFF336699.toInt() }, pixels)
    }

    @Test
    fun `um ponto claro se espalha por igual para os lados`() {
        val pixels = IntArray(49) { black }.also { it[24] = white }
        Blur.apply(pixels, 7, 7, radius = 1, passes = 1)
        assertEquals(0xFF1C1C1C.toInt(), pixels[24])
        assertEquals(pixels[24], pixels[16])
        assertEquals(pixels[24], pixels[32])
        assertTrue(pixels[0] == black && pixels[26] == black)
    }
}
