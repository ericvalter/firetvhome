package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRedirectTest {
    private val amazon = "com.amazon.tv.launcher"
    private val home = "$amazon.ui.HomeActivity_vNext"

    @Test
    fun `redireciona a tela inicial da Amazon`() {
        assertTrue(HomeRedirect.shouldRedirect(amazon, home, now = 10, pausedUntil = 0))
        assertTrue(HomeRedirect.shouldRedirect(amazon, "$amazon.ui.HomeActivity", now = 10, pausedUntil = 10))
    }

    @Test
    fun `nao redireciona fora da tela inicial nem durante a pausa`() {
        assertFalse(HomeRedirect.shouldRedirect(amazon, "$amazon.ui.SettingsActivity", 10, 0))
        assertFalse(HomeRedirect.shouldRedirect("com.netflix.ninja", "com.netflix.HomeActivity", 10, 0))
        assertFalse(HomeRedirect.shouldRedirect(null, null, 10, 0))
        assertFalse(HomeRedirect.shouldRedirect(amazon, home, now = 10, pausedUntil = 11))
    }
}
