package io.github.ericvalter.firetvhome.limit

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import io.github.ericvalter.firetvhome.domain.DAY_MINUTES
import io.github.ericvalter.firetvhome.domain.DayRule
import io.github.ericvalter.firetvhome.domain.LimitRules
import io.github.ericvalter.firetvhome.domain.Pin
import io.github.ericvalter.firetvhome.domain.PinAttempts
import io.github.ericvalter.firetvhome.domain.Remaining
import io.github.ericvalter.firetvhome.domain.TimeLimit
import io.github.ericvalter.firetvhome.domain.Usage
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Regras, senha e uso do dia. Uma só instância por processo, usada na thread principal. */
class LimitStore private constructor(private val app: Context) {
    private val prefs = app.getSharedPreferences("limite_de_tempo", Context.MODE_PRIVATE)
    private val attempts = PinAttempts()

    var enabled: Boolean
        get() = prefs.getBoolean("ligado", false)
        set(value) = prefs.edit { putBoolean("ligado", value) }

    var protectSettings: Boolean
        get() = prefs.getBoolean("proteger_configuracoes", true)
        set(value) = prefs.edit { putBoolean("proteger_configuracoes", value) }

    /** Bloqueio pedido pelo celular. Vale até alguém tirar, com ou sem limite ligado. */
    var lockedNow: Boolean
        get() = prefs.getBoolean("bloqueada_agora", false)
        set(value) = prefs.edit { putBoolean("bloqueada_agora", value) }

    /** Desligar troca a chave e a sessão, e os celulares conectados perdem o acesso. */
    var remoteOn: Boolean
        get() = prefs.getBoolean("celular", false)
        set(value) = prefs.edit {
            putBoolean("celular", value)
            if (!value) {
                remove(REMOTE_KEY)
                remove(REMOTE_SESSION)
            }
        }

    val remoteKey: String get() = secret(REMOTE_KEY)

    /** Entregue a quem acerta a senha. Trocar a senha obriga os celulares a entrar de novo. */
    val remoteSession: String get() = secret(REMOTE_SESSION)

    private fun secret(name: String): String =
        prefs.getString(name, null) ?: Pin.secret().also { prefs.edit { putString(name, it) } }

    val hasPin: Boolean get() = prefs.contains(PIN)

    var rules: LimitRules
        get() = LimitRules().let { LimitRules(loadRule("semana", it.weekdays), loadRule("fim_de_semana", it.weekend)) }
        set(value) = prefs.edit {
            fun put(name: String, rule: DayRule) {
                putInt("${name}_minutos", rule.limitMinutes ?: NO_LIMIT)
                putInt("${name}_das", rule.fromMinute)
                putInt("${name}_ate", rule.untilMinute)
            }
            put("semana", value.weekdays)
            put("fim_de_semana", value.weekend)
        }

    private fun loadRule(name: String, default: DayRule) = DayRule(
        prefs.getInt("${name}_minutos", default.limitMinutes ?: NO_LIMIT).takeIf { it != NO_LIMIT },
        prefs.getInt("${name}_das", default.fromMinute),
        prefs.getInt("${name}_ate", default.untilMinute),
    )

    private var current = Usage(prefs.getLong("dia", 0), prefs.getLong("usado", 0), prefs.getLong("liberado", 0))

    val usage: Usage
        get() = TimeLimit.onDay(current, now().toLocalDate().toEpochDay()).also { current = it }

    val remaining: Remaining get() = TimeLimit.remaining(rules, usage, now())

    /** Trocar o fuso nas configurações da TV não adianta o dia: vale o fuso de quando a senha foi criada. */
    private fun now(): LocalDateTime =
        LocalDateTime.now(prefs.getString("fuso", null)?.let(ZoneId::of) ?: ZoneId.systemDefault())

    fun watch(seconds: Long) {
        current = TimeLimit.watch(usage, seconds)
    }

    fun saveUsage() = prefs.edit {
        putLong("dia", current.epochDay)
        putLong("usado", current.usedSeconds)
        putLong("liberado", current.freeSeconds)
    }

    /** Recomeça o dia, inclusive se a data guardada estiver errada. */
    fun resetToday() {
        current = Usage(now().toLocalDate().toEpochDay())
        saveUsage()
    }

    /** Minutos nulos liberam até o fim do dia. */
    fun allow(minutes: Int?) {
        val seconds = minutes?.times(60L) ?: (DAY_MINUTES * 60L - LocalTime.from(now()).toSecondOfDay())
        current = usage.run { copy(freeSeconds = if (minutes == null) seconds else freeSeconds + seconds) }
        saveUsage()
    }

    fun setPin(pin: String) = prefs.edit {
        putString(PIN, Pin.seal(pin))
        putString("fuso", ZoneId.systemDefault().id)
        remove(REMOTE_SESSION)
    }

    /** Nulo quando a senha está certa; senão, o texto a mostrar. */
    fun checkPin(pin: String, attempts: PinAttempts = this.attempts): String? {
        val now = SystemClock.elapsedRealtime()
        val wait = attempts.waitSeconds(now)
        if (wait > 0) return "Muitas senhas erradas. Espere $wait segundos."
        val sealed = prefs.getString(PIN, null)
        if (sealed != null && Pin.matches(pin, sealed)) {
            attempts.succeeded()
            return null
        }
        attempts.failed(now)
        return "Senha errada"
    }

    /** Saída de emergência: desliga e esquece a senha, sem apagar as regras. */
    fun turnOffAndForgetPin() {
        attempts.succeeded()
        remoteOn = false
        prefs.edit {
            putBoolean("ligado", false)
            putBoolean("bloqueada_agora", false)
            remove(PIN)
        }
    }

    companion object {
        private const val PIN = "senha"
        private const val REMOTE_KEY = "celular_chave"
        private const val REMOTE_SESSION = "celular_sessao"
        private const val NO_LIMIT = -1

        private var instance: LimitStore? = null

        fun of(context: Context): LimitStore {
            val app = context.applicationContext
            return instance?.takeIf { it.app === app } ?: LimitStore(app).also { instance = it }
        }
    }
}
