package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppCatalogTest {
    private fun app(name: String, label: String = name, forTv: Boolean = true, activity: String = "Main") =
        AppEntry(name, activity, label, forTv)

    @Test
    fun `um cartao por app, com a entrada de TV na frente`() {
        val content = AppCatalog.arrange(
            listOf(app("a", forTv = false, activity = "Celular"), app("a", activity = "Tv"), app("nosso")),
            favorites = emptySet(),
            ownPackage = "nosso",
        )
        assertEquals(listOf("Tv"), content.others.map { it.activity })
    }

    @Test
    fun `separa favoritos e ordena sem diferenciar maiusculas e acentos`() {
        val content = AppCatalog.arrange(
            listOf(app("z", "Zoom"), app("n", "netflix"), app("a", "Ágil"), app("b", "Brasil")),
            favorites = setOf("n", "desinstalado"),
            ownPackage = "nosso",
        )
        assertEquals(listOf("netflix"), content.favorites.map { it.label })
        assertEquals(listOf("Ágil", "Brasil", "Zoom"), content.others.map { it.label })
    }
}
