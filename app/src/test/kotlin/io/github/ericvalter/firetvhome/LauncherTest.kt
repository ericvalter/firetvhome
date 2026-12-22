package io.github.ericvalter.firetvhome

import android.Manifest.permission.WRITE_SECURE_SETTINGS
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.Looper
import android.provider.Settings.Secure
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.ericvalter.firetvhome.home.HomeButtonService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.io.File
import java.time.Duration

/** Roda no Android 11, a versão por trás do Fire OS 8. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class LauncherTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun installApps() {
        listOf("Netflix", "Prime Video", "Spotify", "YouTube", "VLC", "Downloader").forEach(::install)
    }

    private fun install(label: String) {
        val component = ComponentName("teste.${label.lowercase().replace(" ", "")}", "Main")
        val packages = shadowOf(app.packageManager)
        packages.addActivityIfNotPresent(component).nonLocalizedLabel = label
        packages.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) },
        )
    }

    private fun launcher(block: () -> Unit) = ActivityScenario.launch(MainActivity::class.java).use {
        compose.waitUntilAtLeastOneExists(hasText("Netflix"), 10_000)
        block()
    }

    /** Mesmo caminho do controle remoto: foco e botão OK. */
    private fun pressOk(text: String) {
        compose.onNodeWithText(text).requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
    }

    /** Imagem em app/build/screenshots, para conferir o visual sem a TV. */
    private fun screenshot(name: String) {
        val file = File("build/screenshots/$name.png")
        file.parentFile!!.mkdirs()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `mostra os apps e abre o escolhido`() = launcher {
        pressOk("Netflix")
        compose.waitForIdle()
        assertEquals(ComponentName("teste.netflix", "Main"), shadowOf(app).nextStartedActivity.component)
    }

    @Test
    fun `segurar OK inclui e tira dos favoritos`() = launcher {
        compose.onNodeWithText("Favoritos").assertDoesNotExist()
        compose.onNodeWithText("Netflix").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Favoritos").assertExists()
        screenshot("inicio")
        compose.onNodeWithText("Netflix").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Favoritos").assertDoesNotExist()
    }

    @Test
    fun `sem a permissao os ajustes explicam o que fazer`() = launcher {
        pressOk("Ajustes")
        compose.onNodeWithText("WRITE_SECURE_SETTINGS", substring = true).assertExists()
        compose.onNodeWithText("Usar o botão Home").assertDoesNotExist()
    }

    @Test
    fun `liga e desliga o botao Home preservando outros servicos`() {
        shadowOf(app).grantPermissions(WRITE_SECURE_SETTINGS)
        Secure.putString(app.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES, "outro/.Servico")
        fun services() = Secure.getString(app.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES)

        launcher {
            pressOk("Ajustes")
            pressOk("Usar o botão Home")
            compose.onNodeWithText("Não usar o botão Home").assertExists()
            assertNotEquals("outro/.Servico", services())
            screenshot("ajustes")

            pressOk("Não usar o botão Home")
            compose.waitForIdle()
            assertEquals("outro/.Servico", services())
        }
    }

    private fun connectedService(): HomeButtonService {
        val service = Robolectric.setupService(HomeButtonService::class.java)
        service.onServiceConnected()
        return service
    }

    private fun coverCount(): Int {
        val windows = app.getSystemService(WindowManager::class.java)
        return Shadow.extract<ShadowWindowManagerImpl>(windows).views
            .count { (it.layoutParams as? WindowManager.LayoutParams)?.type == TYPE_ACCESSIBILITY_OVERLAY }
    }

    @Test
    fun `ao ligar a TV abre o launcher e a cobertura sai quando ele aparece`() {
        HomeButtonService.launcherFocusChanged(false)
        connectedService()
        assertEquals(ComponentName(app, MainActivity::class.java), shadowOf(app).nextStartedActivity.component)
        assertEquals(1, coverCount())

        HomeButtonService.launcherFocusChanged(true)
        assertEquals(0, coverCount())
    }

    @Test
    fun `a cobertura sai sozinha se o launcher nao abrir`() {
        HomeButtonService.launcherFocusChanged(false)
        connectedService()
        assertEquals(1, coverCount())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertEquals(0, coverCount())
    }

    @Test
    fun `ligar o botao Home com o launcher na frente nao reabre a tela`() {
        HomeButtonService.launcherFocusChanged(true)
        connectedService()
        assertNull(shadowOf(app).nextStartedActivity)
        assertEquals(0, coverCount())
    }

    @Test
    fun `tela inicial da Amazon chama o launcher, salvo quando o usuario pediu por ela`() {
        val service = connectedService()
        shadowOf(app).clearNextStartedActivities()
        fun show(name: String) = service.onAccessibilityEvent(
            AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
                packageName = "com.amazon.tv.launcher"
                className = "com.amazon.tv.launcher.ui.$name"
            },
        )
        val launcher = ComponentName(app, MainActivity::class.java)

        show("Outra")
        assertNull(shadowOf(app).nextStartedActivity)
        show("HomeActivity_vNext")
        assertEquals(launcher, shadowOf(app).nextStartedActivity.component)

        HomeButtonService.pause()
        show("HomeActivity_vNext")
        assertNull(shadowOf(app).nextStartedActivity)

        ShadowSystemClock.advanceBy(Duration.ofSeconds(6))
        show("HomeActivity_vNext")
        assertEquals(launcher, shadowOf(app).nextStartedActivity.component)
    }
}
