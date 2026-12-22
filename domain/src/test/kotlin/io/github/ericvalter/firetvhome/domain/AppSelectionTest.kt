package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSelectionTest {
    private fun app(packageName: String, label: String) = AppEntry(packageName, "Main", label, forTv = true)

    private val installed = listOf(
        app("com.apple.atve.amazon.appletv", "Apple TV"),
        app("com.disney.disneyplus", "Disney+"),
        app("downloader", "Downloader"),
        app("pacote.novo.hbo", "HBO  Max"),
        app("com.netflix.ninja", "Netflix"),
        app("com.amazon.firebat", "Prime Video"),
        app("com.spotify.tv.android", "Spotify"),
        app("com.amazon.firetv.youtube", "YouTube"),
        app("com.amazon.firetv.youtube.kids", "YouTube Kids"),
    )

    @Test
    fun `comeca com os sete apps pedidos, nessa ordem`() {
        assertEquals(
            listOf("Netflix", "Prime Video", "Disney+", "Spotify", "YouTube", "HBO  Max", "Apple TV"),
            AppSelection.visible(installed, saved = null).map { it.label },
        )
    }

    @Test
    fun `incluir poe no fim e tirar preserva a ordem`() {
        val added = AppSelection.toggle(installed, null, "downloader")
        assertEquals("downloader", added.last())
        assertEquals(8, added.size)
        assertEquals(added - "com.netflix.ninja", AppSelection.toggle(installed, added, "com.netflix.ninja"))
    }

    @Test
    fun `escolha vazia continua vazia e app desinstalado nao aparece`() {
        assertEquals(emptyList<AppEntry>(), AppSelection.visible(installed, emptyList()))
        assertEquals(
            listOf("Downloader"),
            AppSelection.visible(installed, listOf("sumiu", "downloader")).map { it.label },
        )
    }
}
