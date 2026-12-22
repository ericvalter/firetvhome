package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AccentTest {
    private val red = 0xFFE50914.toInt()
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun `cor viva vence preto e branco`() {
        assertEquals(red, Accent.of(intArrayOf(black, black, white, red)))
    }

    @Test
    fun `imagem sem cor usa a padrao`() {
        assertEquals(Accent.of(intArrayOf()), Accent.of(intArrayOf(black, white)))
    }
}
