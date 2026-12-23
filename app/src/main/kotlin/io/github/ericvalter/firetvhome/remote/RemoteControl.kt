package io.github.ericvalter.firetvhome.remote

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.github.ericvalter.firetvhome.R
import io.github.ericvalter.firetvhome.domain.BlockReason
import io.github.ericvalter.firetvhome.domain.DayRule
import io.github.ericvalter.firetvhome.domain.HttpRequest
import io.github.ericvalter.firetvhome.domain.PinAttempts
import io.github.ericvalter.firetvhome.limit.LimitStore
import io.github.ericvalter.firetvhome.limit.TimeLimitService
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Página do limite de tempo para o celular, servida pela própria TV.
 * O endereço tem uma chave aleatória, que só aparece no QR code; por cima dela vai a senha.
 */
class RemoteControl private constructor(private val app: Context) {
    private val store = LimitStore.of(app)
    private val main = Handler(Looper.getMainLooper())
    // Separadas das tentativas na TV: quem errar pelo celular não atrapalha quem está no controle.
    private val attempts = PinAttempts()
    private var server: WebServer? = null

    /** Endereço para o QR code; nulo sem rede ou se a porta estiver ocupada. */
    val url: String?
        get() {
            val port = server?.port ?: return null
            val address = homeAddress() ?: return null
            return "http://$address:$port/${store.remoteKey}/"
        }

    val port: Int? get() = server?.port

    /** Liga ou desliga conforme a escolha guardada. Pode ser chamado a qualquer hora. */
    fun update(port: Int = PORT) {
        val on = store.remoteOn && store.hasPin
        if (!on) {
            server?.close()
            server = null
        } else if (server == null) {
            server = try {
                WebServer(port, ::answer)
            } catch (error: IOException) {
                Log.w(TAG, "Porta $port ocupada", error)
                null
            }
        }
    }

    private fun homeAddress(): String? = NetworkInterface.getNetworkInterfaces().asSequence()
        .filter { it.isUp && !it.isLoopback && !it.isVirtual && !it.isPointToPoint }
        // A Fire TV também tem interfaces de espelhamento de tela, que o celular não alcança.
        .sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("eth")) 0 else 1 }
        .flatMap { it.inetAddresses.asSequence() }
        .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
        ?.hostAddress

    private fun answer(request: HttpRequest): WebResponse {
        // As regras e o bloqueio só podem ser mexidos na thread principal.
        val task = FutureTask { route(request) }
        main.post(task)
        return try {
            task.get(ANSWER_SECONDS, TimeUnit.SECONDS) ?: file(request)
        } catch (error: ExecutionException) {
            val invalid = error.cause is JSONException || error.cause is IllegalArgumentException
            if (!invalid) Log.e(TAG, "Falha ao responder", error)
            failure(if (invalid) 400 else 500, "A TV não entendeu o pedido.")
        } catch (_: TimeoutException) {
            task.cancel(false)
            failure(503, "A TV demorou para responder.")
        }
    }

    /** Nulo quando a chave confere e o pedido é de um arquivo, lido fora da thread principal. */
    private fun route(request: HttpRequest): WebResponse? {
        val parts = request.path.split('/')
        if (parts.size != 3 || !same(parts[1], store.remoteKey)) return WebResponse(404, "text/plain", ByteArray(0))
        val action = "${request.method} ${parts[2]}"
        when (action) {
            "GET ", "GET icone.png" -> return null
            "POST entrar" -> {
                val error = store.checkPin(JSONObject(request.body).getString("senha"), attempts)
                return if (error == null) json(JSONObject().put("sessao", store.remoteSession)) else failure(403, error)
            }
        }
        if (!same(request.header("X-Sessao").orEmpty(), store.remoteSession)) return failure(401, "Entre com a senha.")
        when (action) {
            "GET estado" -> Unit
            "POST estado" -> change(JSONObject(request.body))
            "POST dar" -> {
                val body = JSONObject(request.body)
                val minutes = if (body.isNull("minutos")) null else body.getInt("minutos")
                require(minutes == null || minutes in 1..MAX_EXTRA_MINUTES)
                store.lockedNow = false
                store.allow(minutes)
            }
            "POST bloquear" -> store.lockedNow = true
            "POST desbloquear" -> store.lockedNow = false
            "POST zerar" -> store.resetToday()
            else -> return failure(404, "A TV não conhece este pedido.")
        }
        if (request.method == "POST") {
            TimeLimitService.sync(app)
            TimeLimitService.refresh()
        }
        return json(state())
    }

    private fun file(request: HttpRequest) = if (request.path.endsWith("/")) {
        WebResponse(200, "text/html; charset=utf-8", app.assets.open("celular.html").use { it.readBytes() })
    } else {
        WebResponse(200, "image/png", icon())
    }

    private fun change(body: JSONObject) {
        // Confere tudo antes de gravar, para um pedido ruim não valer pela metade.
        val rules = store.rules
        val updated = rules.copy(
            weekdays = body.optJSONObject("semana")?.let(::rule) ?: rules.weekdays,
            weekend = body.optJSONObject("fim_de_semana")?.let(::rule) ?: rules.weekend,
        )
        val enabled = if (body.has("ligado")) body.getBoolean("ligado") else store.enabled
        store.rules = updated
        store.enabled = enabled
    }

    private fun rule(body: JSONObject): DayRule {
        val minutes = if (body.isNull("minutos")) null else body.getInt("minutos")
        return DayRule(minutes, body.getInt("das"), body.getInt("ate")).also { require(it.isValid) }
    }

    private fun state(): JSONObject {
        fun rule(rule: DayRule) = JSONObject()
            .put("minutos", rule.limitMinutes ?: JSONObject.NULL)
            .put("das", rule.fromMinute)
            .put("ate", rule.untilMinute)

        val usage = store.usage
        val remaining = store.remaining
        val weekend = LocalDate.ofEpochDay(usage.epochDay).dayOfWeek.let { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY }
        val reason = when {
            store.lockedNow -> "agora"
            !store.enabled || !remaining.isBlocked -> null
            remaining.reason == BlockReason.OUT_OF_HOURS -> "horario"
            else -> "tempo"
        }
        return JSONObject()
            .put("ligado", store.enabled)
            // O Android pode desligar o serviço, e aí nada bloqueia: o celular precisa saber.
            .put("funcionando", TimeLimitService.isRunning)
            .put("bloqueio", reason ?: JSONObject.NULL)
            .put("usado", usage.usedSeconds)
            .put("liberado", usage.freeSeconds)
            .put("restante", remaining.seconds ?: JSONObject.NULL)
            .put("hoje", if (weekend) "fim_de_semana" else "semana")
            .put("semana", rule(store.rules.weekdays))
            .put("fim_de_semana", rule(store.rules.weekend))
    }

    private fun json(body: JSONObject, status: Int = 200) =
        WebResponse(status, "application/json; charset=utf-8", body.toString().toByteArray())

    private fun failure(status: Int, text: String) = json(JSONObject().put("erro", text), status)

    private fun same(given: String, expected: String) = MessageDigest.isEqual(given.toByteArray(), expected.toByteArray())

    private fun icon(): ByteArray {
        val bitmap = Bitmap.createBitmap(ICON_PIXELS, ICON_PIXELS, Bitmap.Config.ARGB_8888)
        app.getDrawable(R.drawable.icon)!!.run {
            setBounds(0, 0, ICON_PIXELS, ICON_PIXELS)
            draw(Canvas(bitmap))
        }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    companion object {
        private const val TAG = "ControlePeloCelular"
        private const val PORT = 8765
        private const val ANSWER_SECONDS = 5L
        private const val MAX_EXTRA_MINUTES = 12 * 60
        private const val ICON_PIXELS = 180

        @SuppressLint("StaticFieldLeak") // Guarda só o contexto do aplicativo.
        private var instance: RemoteControl? = null

        fun of(context: Context): RemoteControl {
            val app = context.applicationContext
            return instance?.takeIf { it.app === app } ?: RemoteControl(app).also { instance = it }
        }
    }
}
