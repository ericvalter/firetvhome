package io.github.ericvalter.firetvhome

import android.Manifest.permission.WRITE_SECURE_SETTINGS
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.provider.Settings.Secure
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
import android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.ericvalter.firetvhome.domain.DayRule
import io.github.ericvalter.firetvhome.domain.LimitRules
import io.github.ericvalter.firetvhome.limit.LimitStore
import io.github.ericvalter.firetvhome.limit.ResetLimitReceiver
import io.github.ericvalter.firetvhome.limit.TimeLimitService
import io.github.ericvalter.firetvhome.remote.RemoteControl
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.io.File
import java.time.Duration

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
class TimeLimitScreensTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val store get() = LimitStore.of(app)
    private var controller: ServiceController<TimeLimitService>? = null

    @After
    fun stopService() {
        controller?.destroy()
        TimeLimitService.launcherShown(false)
    }

    private fun startService(): TimeLimitService {
        val started = Robolectric.buildService(TimeLimitService::class.java).create()
        controller = started
        return started.get().apply { onServiceConnected() }
    }

    /** Uma hora por dia, igual nos dois tipos de dia para o teste não depender da data. */
    private fun oneHour(usedSeconds: Long) {
        store.setPin("1234")
        store.enabled = true
        store.rules = LimitRules(DayRule(60), DayRule(60))
        store.watch(usedSeconds)
    }

    private fun pass(seconds: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
        compose.waitForIdle()
    }

    private fun pressOk(text: String) {
        compose.onNodeWithText(text).requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
    }

    private fun type(pin: String) = pin.forEach { pressOk("$it") }

    private fun screenshot(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        val image = compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A captura do Compose só funciona em uma Activity; a janela do serviço é desenhada direto. */
    private fun overlayScreenshot(name: String) {
        val view = overlayViews().last()
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }.outputStream()
            .use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun overlayViews() = Shadow.extract<ShadowWindowManagerImpl>(app.getSystemService(WindowManager::class.java)).views
        .filter { (it.layoutParams as WindowManager.LayoutParams).type == TYPE_ACCESSIBILITY_OVERLAY }

    private fun overlays() = overlayViews().map { it.layoutParams as WindowManager.LayoutParams }

    private fun services() = Secure.getString(app.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()

    @Test
    fun `cria a senha, liga o limite e ajusta as regras pelo controle`() {
        shadowOf(app).grantPermissions(WRITE_SECURE_SETTINGS)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasContentDescription("Ajustes"), 10_000)
            compose.onNodeWithContentDescription("Ajustes").requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
            pressOk("Limite de tempo")
            compose.onNodeWithText("5").assertIsFocused()
            type("12")
            screenshot("limite-criar-senha")
            type("34")
            type("9999")
            compose.onNodeWithText("As senhas não são iguais", substring = true).assertExists()
            type("1234")

            pressOk("Limitar o tempo de TV")
            assertTrue(store.enabled)
            assertTrue("TimeLimitService" in services())
            assertFalse("HomeButtonService" in services())
            screenshot("limite-regras")

            compose.onAllNodes(hasText("Tempo por dia")).onFirst().requestFocus()
                .performKeyInput {
                    pressKey(Key.DirectionRight)
                    pressKey(Key.DirectionRight)
                    pressKey(Key.DirectionLeft)
                }
            compose.waitForIdle()
            assertEquals(135, store.rules.weekdays.limitMinutes)
            compose.onAllNodes(hasText("Até")).onFirst().requestFocus()
                .performKeyInput { repeat(6) { pressKey(Key.DirectionLeft) } }
            compose.waitForIdle()
            assertEquals(21 * 60, store.rules.weekdays.untilMinute)
            compose.onNodeWithText("Trocar a senha").requestFocus()
            compose.waitForIdle()
            screenshot("limite-regras-fim")

            // O código do celular leva ao endereço da TV e pode ser desligado.
            pressOk("Controlar pelo celular")
            assertTrue(store.remoteOn)
            val remote = RemoteControl.of(app)
            assertEquals(8765, remote.port)
            remote.url?.let { url -> assertTrue(url.endsWith(":8765/${store.remoteKey}/")) }
            screenshot("limite-celular-sem-rede")
            pressOk("Desligar o controle pelo celular")
            assertFalse(store.remoteOn)
            assertNull(remote.port)

            // Sair e voltar pede a senha.
            it.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
            pressOk("Limite de tempo")
            compose.onNodeWithText("Senha do limite de tempo").assertExists()

            // Desligado por fora, o serviço volta quando o launcher aparece.
            Secure.putString(app.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
            it.moveToState(Lifecycle.State.STARTED)
            it.moveToState(Lifecycle.State.RESUMED)
            assertTrue("TimeLimitService" in services())
        }
    }

    @Test
    fun `bloqueia por cima do app quando o tempo acaba e libera com a senha`() {
        oneHour(usedSeconds = 3580)
        startService()
        assertEquals(1, overlays().count { it.flags and FLAG_NOT_FOCUSABLE != 0 })
        pass(25)

        assertEquals(1, overlays().size)
        assertEquals(0, overlays().single().flags and FLAG_NOT_FOCUSABLE)
        assertEquals(ComponentName(app, MainActivity::class.java), shadowOf(app).nextStartedActivity.component)
        compose.onNodeWithText("Liberar com senha").assertIsFocused()
        overlayScreenshot("limite-bloqueio")

        pressOk("Liberar com senha")
        type("1111")
        compose.onNodeWithText("Senha errada").assertExists()
        overlayScreenshot("limite-senha")
        type("1234")
        overlayScreenshot("limite-liberar")
        pressOk("15 minutos")
        assertEquals(0, overlays().size)

        pass(14 * 60)
        assertTrue(overlays().none { it.flags and FLAG_NOT_FOCUSABLE == 0 })
        pass(70)
        compose.onNodeWithText("O tempo de TV de hoje acabou").assertExists()
    }

    @Test
    fun `avisa cinco minutos antes sem tomar o controle`() {
        oneHour(usedSeconds = 3290)
        startService()
        assertEquals(0, overlays().size)
        pass(15)
        compose.onNodeWithText("Faltam 5 minutos de TV").assertExists()
        overlayScreenshot("limite-aviso")
        assertTrue(overlays().single().flags and FLAG_NOT_FOCUSABLE != 0)
        pass(15)
        assertEquals(0, overlays().size)
    }

    @Test
    fun `so conta com um app na frente`() {
        oneHour(usedSeconds = 0)
        startService()
        pass(60)
        assertEquals(60, store.usage.usedSeconds)
        TimeLimitService.launcherShown(true)
        pass(60)
        assertEquals(60, store.usage.usedSeconds)
        TimeLimitService.launcherShown(false)
        app.sendBroadcast(Intent(Intent.ACTION_DREAMING_STARTED))
        pass(60)
        assertEquals(60, store.usage.usedSeconds)
    }

    private fun TimeLimitService.settingsOpened() = onAccessibilityEvent(
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = "com.amazon.tv.settings.v2" },
    )

    @Test
    fun `configuracoes da TV pedem a senha`() {
        oneHour(usedSeconds = 0)
        val service = startService()
        service.settingsOpened()
        compose.onNodeWithText("Senha para abrir as configurações").assertExists()
        pressOk("Voltar")
        assertEquals(0, overlays().size)
        assertEquals(ComponentName(app, MainActivity::class.java), shadowOf(app).nextStartedActivity.component)

        service.settingsOpened()
        type("1234")
        assertEquals(0, overlays().size)
        service.settingsOpened()
        assertEquals(0, overlays().size)

        // Depois de voltar ao launcher, pede de novo.
        TimeLimitService.launcherShown(true)
        TimeLimitService.launcherShown(false)
        service.settingsOpened()
        assertEquals(1, overlays().size)
    }

    @Test
    fun `a saida de emergencia tira o bloqueio e esquece a senha`() {
        oneHour(usedSeconds = 3600)
        startService()
        assertEquals(1, overlays().size)
        ResetLimitReceiver().onReceive(app, Intent())
        assertEquals(0, overlays().size)
        assertFalse(store.enabled)
        assertFalse(store.hasPin)
        assertEquals(60, store.rules.weekdays.limitMinutes)
        pass(30)
        assertEquals(0, overlays().size)
    }

    @Test
    fun `mudar as regras so bloqueia depois de sair da tela`() {
        oneHour(usedSeconds = 3600)
        TimeLimitService.launcherShown(true)
        TimeLimitService.editing(true)
        startService()
        pass(20)
        assertEquals(0, overlays().size)
        TimeLimitService.editing(false)
        assertEquals(1, overlays().size)
    }

    @Test
    fun `desligado nao conta nem bloqueia`() {
        oneHour(usedSeconds = 3600)
        store.enabled = false
        startService()
        pass(60)
        assertEquals(3600, store.usage.usedSeconds)
        assertEquals(0, overlays().size)
        assertNull(shadowOf(app).nextStartedActivity)
    }
}
