package io.github.ericvalter.firetvhome

import android.Manifest.permission.WRITE_SECURE_SETTINGS
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.os.Looper
import android.provider.Settings.Secure
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.width
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.ericvalter.firetvhome.apps.ChosenApps
import io.github.ericvalter.firetvhome.home.HomeButtonService
import java.io.File
import java.time.Duration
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

/** Roda no Android 11, a versão por trás do Fire OS 8. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
class LauncherTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun installApps() {
        install("Netflix", 0xFFE50914)
        install("Prime Video", 0xFF1A98FF)
        install("Disney+", 0xFF113CCF)
        install("Spotify", 0xFF1DB954)
        install("YouTube", 0xFFFF0000)
        install("HBO Max", 0xFF6A1FD0)
        install("Apple TV", 0xFF8E8E93)
        install("Downloader", 0xFFFF7A00)
    }

    private fun install(label: String, color: Long) {
        val component = ComponentName("teste.${label.lowercase().filter(Char::isLetter)}", "Main")
        val packages = shadowOf(app.packageManager)
        packages.addActivityIfNotPresent(component).nonLocalizedLabel = label
        packages.addActivityIcon(component, icon(label, color))
        packages.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) },
        )
    }

    /** Ícone fictício, só para as imagens de conferência. */
    private fun icon(label: String, color: Long): BitmapDrawable {
        val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() }
        val canvas = Canvas(bitmap)
        canvas.drawRoundRect(0f, 0f, 192f, 192f, 44f, 44f, paint)
        paint.apply {
            this.color = Color.WHITE
            textSize = 120f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(label.take(1), 96f, 138f, paint)
        return BitmapDrawable(app.resources, bitmap)
    }

    private fun launcher(block: () -> Unit) = ActivityScenario.launch(MainActivity::class.java).use {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Netflix"), 10_000)
        block()
    }

    /** Mesmo caminho do controle remoto: foco e botão OK. */
    private fun pressOk(text: String) {
        compose.onNodeWithText(text).requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
    }

    /** Aperta uma tecla no que estiver com foco, como o controle faz. */
    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun described(label: String) = compose.onNodeWithContentDescription(label)

    private fun openSettings() {
        described("Ajustes").requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
    }

    private fun assertCentered(label: String) {
        described(label).assertIsFocused()
        val screen = compose.onRoot().getBoundsInRoot()
        val bounds = described(label).getBoundsInRoot()
        assertEquals((screen.width / 2).value, ((bounds.left + bounds.right) / 2).value, 1f)
    }

    /** Imagem em app/build/screenshots, para conferir o visual sem a TV. */
    private fun screenshot(name: String) {
        val file = File("build/screenshots/$name.png")
        file.parentFile!!.mkdirs()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `o app selecionado fica sempre no centro e a fileira da a volta`() = launcher {
        val order = listOf("Netflix", "Prime Video", "Disney+", "Spotify", "YouTube", "HBO Max", "Apple TV")
        order.forEachIndexed { index, label ->
            if (index > 0) press(Key.DirectionRight)
            assertCentered(label)
            if (label == "Netflix" || label == "Spotify") screenshot("inicio-${label.lowercase()}")
        }
        described("Downloader").assertDoesNotExist()
        press(Key.DirectionRight)
        assertCentered("Netflix")
        press(Key.DirectionLeft)
        assertCentered("Apple TV")
    }

    @Test
    fun `OK abre o app do centro`() = launcher {
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        assertEquals(ComponentName("teste.primevideo", "Main"), shadowOf(app).nextStartedActivity.component)
    }

    @Test
    fun `sobe ate Ajustes e desce de volta para o mesmo app`() = launcher {
        repeat(2) { press(Key.DirectionRight) }
        press(Key.DirectionUp)
        described("Ajustes").assertIsFocused()
        screenshot("engrenagem")
        press(Key.DirectionDown)
        assertCentered("Disney+")
    }

    @Test
    fun `escolher aplicativos muda a tela inicial e fica guardado`() {
        launcher {
            openSettings()
            pressOk("Escolher aplicativos")
            compose.waitForIdle()
            screenshot("escolher-aplicativos")
            pressOk("Downloader")
            pressOk("Netflix")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasContentDescription("Prime Video"), 10_000)
            described("Netflix").assertDoesNotExist()
            repeat(6) { press(Key.DirectionRight) }
            assertCentered("Downloader")
        }
    }

    @Test
    fun `com poucos apps a fileira nao se repete`() {
        ChosenApps(app).save(listOf("teste.netflix", "teste.spotify"))
        launcher {
            assertCentered("Netflix")
            press(Key.DirectionLeft)
            assertCentered("Netflix")
            press(Key.DirectionRight)
            press(Key.DirectionRight)
            assertCentered("Spotify")
        }
    }

    @Test
    fun `sem nenhum app escolhido explica o que fazer`() {
        ChosenApps(app).save(emptyList())
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasText("Nenhum aplicativo escolhido"), 10_000)
        }
    }

    @Test
    fun `sem a permissao os ajustes explicam o que fazer`() = launcher {
        openSettings()
        compose.onNodeWithText("WRITE_SECURE_SETTINGS", substring = true).assertExists()
        compose.onNodeWithText("Usar o botão Home").assertDoesNotExist()
    }

    @Test
    fun `liga e desliga o botao Home preservando outros servicos`() {
        shadowOf(app).grantPermissions(WRITE_SECURE_SETTINGS)
        Secure.putString(app.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES, "outro/.Servico")
        fun services() = Secure.getString(app.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES)

        launcher {
            openSettings()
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
