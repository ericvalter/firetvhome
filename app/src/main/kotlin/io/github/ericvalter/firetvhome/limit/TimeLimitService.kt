package io.github.ericvalter.firetvhome.limit

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import io.github.ericvalter.firetvhome.MainActivity
import io.github.ericvalter.firetvhome.domain.TimeLimit
import io.github.ericvalter.firetvhome.home.HomeButtonSwitch
import io.github.ericvalter.firetvhome.remote.RemoteControl

/**
 * Conta o tempo de TV e cobre a tela quando ele acaba.
 * É separado do serviço do botão Home para que um defeito aqui não derrube o outro.
 */
class TimeLimitService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { onTick() }
    private val store by lazy { LimitStore.of(this) }
    private val lock by lazy { LockWindow(this) }
    private val warning by lazy { WarningWindow(this) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val silence = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
        .setOnAudioFocusChangeListener {}
        .build()

    private var lastTick = 0L
    private var lastSave = 0L
    private var before: Long? = null
    private var dreaming = false
    private var settingsAllowedUntil = 0L
    private var guarded = emptySet<String>()

    private val dreams = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            dreaming = intent.action == Intent.ACTION_DREAMING_STARTED
        }
    }

    public override fun onServiceConnected() {
        connected = this
        registerReceiver(
            dreams,
            IntentFilter(Intent.ACTION_DREAMING_STARTED).apply { addAction(Intent.ACTION_DREAMING_STOPPED) },
        )
        // O nome do app de configurações varia entre as versões do Fire OS.
        val settings = Intent(Settings.ACTION_SETTINGS).resolveActivity(packageManager)?.packageName
        guarded = GUARDED + listOfNotNull(settings)
        serviceInfo?.let { info ->
            info.packageNames = guarded.toTypedArray()
            serviceInfo = info
        }
        lastTick = SystemClock.elapsedRealtime()
        RemoteControl.of(this).update()
        onTick()
    }

    override fun onDestroy() {
        if (connected === this) {
            connected = null
            handler.removeCallbacks(tick)
            unregisterReceiver(dreams)
            store.saveUsage()
            warning.hide()
            unlock()
        }
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    private fun onTick() {
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, TICK_MILLIS)

        val now = SystemClock.elapsedRealtime()
        // Com a TV dormindo os ciclos param; esse intervalo não é uso.
        val seconds = ((now - lastTick) / 1000).coerceAtMost(MAX_STEP_SECONDS)
        lastTick += if (now - lastTick > MAX_STEP_SECONDS * 1000) now - lastTick else seconds * 1000
        if (!store.enabled && !store.lockedNow) {
            before = null
            unlock()
            return
        }

        val watching = store.enabled && power.isInteractive && !dreaming && !launcherInFront && !lock.isShown
        if (watching) store.watch(seconds)
        if (now - lastSave >= SAVE_MILLIS) {
            lastSave = now
            store.saveUsage()
        }
        if (!editing) apply()
    }

    private fun apply() {
        if (store.lockedNow) {
            warning.hide()
            lock.show(Lock.Now, store, onAllow = {
                store.lockedNow = false
                unlock()
                // O tempo do dia também pode ter acabado.
                onTick()
            })
            if (power.isInteractive) stopWhatIsPlaying()
            return
        }
        if (lock.shown == Lock.Now) unlock()
        val remaining = store.remaining
        if (remaining.isBlocked) {
            if (lock.shown !is Lock.Time) {
                store.saveUsage()
                warning.hide()
                Log.i(TAG, "Bloqueado: ${remaining.reason}")
            }
            lock.show(Lock.Time(remaining.reason, store.rules), store, ::onTimeAllowed)
            // Também segura o que for aberto por voz com a tela bloqueada.
            if (power.isInteractive) stopWhatIsPlaying()
        } else {
            if (lock.shown is Lock.Time) unlock()
            TimeLimit.warning(before, remaining.seconds)?.let { if (!lock.isShown && !launcherInFront) warning.show(it) }
        }
        before = remaining.seconds
    }

    private fun stopWhatIsPlaying() {
        audio.requestAudioFocus(silence)
        if (!launcherInFront) openLauncher()
    }

    private fun onTimeAllowed(minutes: Int?) {
        store.allow(minutes)
        before = null
        unlock()
    }

    private fun unlock() {
        if (!lock.isShown) return
        lock.hide()
        audio.abandonAudioFocusRequest(silence)
    }

    /** Nas configurações dá para desinstalar ou parar o app, então elas também pedem a senha. */
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.packageName?.toString() !in guarded) return
        if (!store.enabled || !store.protectSettings || !store.hasPin || lock.isShown) return
        if (SystemClock.elapsedRealtime() < settingsAllowedUntil) return
        lock.show(
            Lock.Settings,
            store,
            onAllow = {
                settingsAllowedUntil = SystemClock.elapsedRealtime() + SETTINGS_MILLIS
                unlock()
            },
            onCancel = {
                openLauncher()
                unlock()
            },
        )
    }

    private fun onLauncherShown() {
        if (lock.shown == Lock.Settings) unlock()
        settingsAllowedUntil = 0
    }

    private fun openLauncher() = startActivity(
        Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle(),
    )

    companion object {
        private const val TAG = "TimeLimitService"
        private const val TICK_MILLIS = 5_000L
        private const val MAX_STEP_SECONDS = 15L
        private const val SAVE_MILLIS = 30_000L
        private const val SETTINGS_MILLIS = 10 * 60_000L

        /** Telas por onde se desinstala ou para um app. */
        private val GUARDED = setOf(
            "com.amazon.tv.settings.v2",
            "com.amazon.tv.settings",
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
        )

        // O serviço e a tela rodam no mesmo processo, sempre na thread principal.
        private var connected: TimeLimitService? = null
        private var launcherInFront = false
        private var editing = false

        fun launcherShown(inFront: Boolean) {
            launcherInFront = inFront
            if (!inFront) editing = false
            if (inFront) connected?.onLauncherShown()
        }

        /** Com as regras abertas nada bloqueia: passar por um horário já vencido fecharia a tela no meio da escolha. */
        fun editing(open: Boolean) {
            editing = open
            if (!open) refresh()
        }

        val isRunning: Boolean get() = connected != null

        /** Com a tela coberta por nós, nenhuma outra cobertura pode esconder o aviso e o teclado da senha. */
        val isLocking: Boolean get() = connected?.lock?.isShown == true

        /** Mantém o serviço ligado enquanto houver limite ou celular para atender. */
        fun sync(context: Context) {
            val store = LimitStore.of(context)
            val switch = HomeButtonSwitch(context, TimeLimitService::class.java)
            val on = store.enabled || store.remoteOn || store.lockedNow
            if (switch.isAllowed && switch.isOn != on) switch.set(on)
        }

        /** Aplica na hora uma mudança feita nos ajustes. */
        fun refresh() {
            connected?.onTick()
        }
    }
}
