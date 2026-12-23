package io.github.ericvalter.firetvhome

import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import io.github.ericvalter.firetvhome.domain.DayRule
import io.github.ericvalter.firetvhome.domain.LimitRules
import io.github.ericvalter.firetvhome.home.HomeButtonService
import io.github.ericvalter.firetvhome.home.HomeCover
import io.github.ericvalter.firetvhome.limit.LimitStore
import io.github.ericvalter.firetvhome.limit.ResetLimitReceiver
import io.github.ericvalter.firetvhome.limit.TimeLimitService
import io.github.ericvalter.firetvhome.remote.RemoteControl
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import kotlin.concurrent.thread

/** Conversa com o servidor de verdade, por HTTP, como o celular. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
class RemoteControlTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val store get() = LimitStore.of(app)
    private val remote get() = RemoteControl.of(app)
    private var service: ServiceController<TimeLimitService>? = null

    @Before
    fun turnOn() {
        store.setPin("1234")
        store.rules = LimitRules(DayRule(60), DayRule(60))
        store.remoteOn = true
        remote.update(port = 0)
        service = Robolectric.buildService(TimeLimitService::class.java).create().also { it.get().onServiceConnected() }
    }

    @After
    fun turnOff() {
        service?.destroy()
        store.remoteOn = false
        remote.update()
    }

    private class Answer(val status: Int, val text: String) {
        val json get() = JSONObject(text)
    }

    private fun request(action: String, body: String? = null, session: String? = null, key: String = store.remoteKey): Answer {
        val port = remote.port
        val task = FutureTask(
            Callable {
                val url = URI("http://127.0.0.1:$port/$key/$action").toURL()
                val connection = url.openConnection(Proxy.NO_PROXY) as HttpURLConnection
                session?.let { connection.setRequestProperty("X-Sessao", it) }
                if (body != null) {
                    connection.doOutput = true
                    connection.outputStream.use { it.write(body.toByteArray()) }
                }
                val status = connection.responseCode
                val stream = if (status < 400) connection.inputStream else connection.errorStream
                Answer(status, stream?.use { it.readBytes().decodeToString() }.orEmpty())
            },
        )
        thread { task.run() }
        // A resposta é montada na thread principal, que no teste é esta.
        while (!task.isDone) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(2)
        }
        return task.get()
    }

    private fun enter() = request("entrar", """{"senha":"1234"}""").json.getString("sessao")

    private fun locks() = overlays().size

    private fun overlays(): List<View> = Shadow.extract<ShadowWindowManagerImpl>(app.getSystemService(WindowManager::class.java)).views
        .filter { (it.layoutParams as WindowManager.LayoutParams).type == TYPE_ACCESSIBILITY_OVERLAY }

    private fun pressOk(text: String) {
        compose.onNodeWithText(text).requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
    }

    @Test
    fun `sem a chave do codigo ou sem a senha nada responde`() {
        assertEquals(404, request("", key = "outra").status)
        assertEquals(404, request("entrar", """{"senha":"1234"}""", key = "outra").status)
        assertEquals(401, request("estado").status)
        assertEquals(401, request("bloquear", "{}", session = "outra").status)
        assertFalse(store.lockedNow)
        val page = request("")
        assertEquals(200, page.status)
        assertTrue("Tempo de TV" in page.text)
        assertFalse(store.remoteSession in page.text)
    }

    @Test
    fun `cinco senhas erradas no celular nao prendem quem esta na TV`() {
        repeat(5) { assertEquals(403, request("entrar", """{"senha":"0000"}""").status) }
        assertTrue("Espere" in request("entrar", """{"senha":"1234"}""").json.getString("erro"))
        assertNull(store.checkPin("1234"))
    }

    @Test
    fun `liga o limite e muda as regras`() {
        val session = enter()
        val answer = request(
            "estado",
            """{"ligado":true,"semana":{"minutos":90,"das":480,"ate":1200},"fim_de_semana":{"minutos":null,"das":0,"ate":1440}}""",
            session,
        )
        assertEquals(200, answer.status)
        assertTrue(answer.json.getBoolean("ligado"))
        assertTrue(answer.json.getBoolean("funcionando"))
        assertTrue(store.enabled)
        assertEquals(LimitRules(DayRule(90, 480, 1200), DayRule(null)), store.rules)
    }

    @Test
    fun `pedido invalido nao muda nada`() {
        val session = enter()
        val before = store.rules
        assertEquals(400, request("estado", """{"ligado":true,"semana":{"minutos":7,"das":0,"ate":1440}}""", session).status)
        assertEquals(400, request("estado", "isto nao e json", session).status)
        assertEquals(400, request("dar", """{"minutos":-5}""", session).status)
        assertEquals(404, request("outro", "{}", session).status)
        assertEquals(before, store.rules)
        assertFalse(store.enabled)
    }

    @Test
    fun `bloqueia na hora mesmo sem limite e a senha na TV libera`() {
        val session = enter()
        assertEquals("agora", request("bloquear", "{}", session).json.getString("bloqueio"))
        assertEquals(1, locks())
        compose.onNodeWithText("A TV foi bloqueada pelo celular.").assertExists()

        // O botão Home não pode esconder o bloqueio atrás da cobertura dele.
        val home = Robolectric.setupService(HomeButtonService::class.java)
        HomeCover(home).show()
        assertEquals(1, locks())

        request("desbloquear", "{}", session)
        assertEquals(0, locks())

        request("bloquear", "{}", session)
        pressOk("Liberar com senha")
        "1234".forEach { pressOk("$it") }
        assertEquals(0, locks())
        assertFalse(store.lockedNow)
    }

    @Test
    fun `dar mais tempo tira o bloqueio`() {
        val session = enter()
        store.watch(3600)
        assertEquals("tempo", request("estado", """{"ligado":true}""", session).json.getString("bloqueio"))
        assertEquals(1, locks())
        val answer = request("dar", """{"minutos":15}""", session).json
        assertTrue(answer.isNull("bloqueio"))
        assertEquals(900, answer.getInt("restante"))
        assertEquals(0, locks())
        request("zerar", "{}", session)
        assertEquals(0, store.usage.usedSeconds)
    }

    @Test
    fun `trocar a senha ou desligar tira o acesso dos celulares`() {
        val session = enter()
        store.setPin("5678")
        assertEquals(401, request("estado", session = session).status)

        val key = store.remoteKey
        ResetLimitReceiver().onReceive(app, Intent())
        assertNull(remote.port)
        store.setPin("1234")
        store.remoteOn = true
        remote.update(port = 0)
        assertEquals(404, request("", key = key).status)
        assertEquals(200, request("").status)
    }
}
