package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppCatalogTest {
    private fun app(name: String, label: String = name, forTv: Boolean = true, activity: String = "Main") =
        AppEntry(name, activity, label, forTv)

    @Test
    fun `uma entrada por app, com a de TV na frente`() {
        val apps = AppCatalog.arrange(
            listOf(app("a", forTv = false, activity = "Celular"), app("a", activity = "Tv"), app("nosso")),
            ownPackage = "nosso",
        )
        assertEquals(listOf("Tv"), apps.map { it.activity })
    }

    @Test
    fun `ordena sem diferenciar maiusculas e acentos`() {
        val apps = AppCatalog.arrange(listOf(app("z", "Zoom"), app("n", "netflix"), app("a", "Ágil")), "nosso")
        assertEquals(listOf("Ágil", "netflix", "Zoom"), apps.map { it.label })
    }
}
