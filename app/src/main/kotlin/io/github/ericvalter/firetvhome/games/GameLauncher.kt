package io.github.ericvalter.firetvhome.games

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.os.SystemClock
import android.provider.Settings
import io.github.ericvalter.firetvhome.domain.Game
import io.github.ericvalter.firetvhome.domain.RetroArch

class GameLauncher(private val context: Context) {
    /** O jogo que ainda pode estar aberto no RetroArch, com a hora em que foi chamado. */
    private var open: Game? = null
    private var openedAt = 0L

    val isRetroArchInstalled: Boolean
        get() = retroArch() != null

    private fun retroArch(): ApplicationInfo? = RetroArch.PACKAGES.firstNotNullOfOrNull {
        try {
            context.packageManager.getApplicationInfo(it, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    /** Chame quando o launcher volta para a frente. */
    fun returned() {
        // Voltar logo indica que o jogo não abriu; na próxima vez, começa do zero.
        if (SystemClock.elapsedRealtime() - openedAt < FAILED_MILLIS) open = null
    }

    /** Devolve false quando o RetroArch não está instalado ou não abre. */
    @Suppress("DEPRECATION") // Funciona com o targetSdk 29: docs/decisions/0003
    fun launch(game: Game): Boolean {
        val app = retroArch() ?: return false
        val extras = RetroArch.extras(
            game,
            packageName = app.packageName,
            dataDir = app.dataDir,
            apk = app.sourceDir,
            storage = Environment.getExternalStorageDirectory().path,
        )
        val intent = Intent()
            .setClassName(app.packageName, RetroArch.ACTIVITY)
            .putExtra("IME", Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        extras.forEach { (key, value) -> intent.putExtra(key, value) }
        // O mesmo jogo continua de onde parou. Nos outros casos, o RetroArch precisa começar do zero:
        // trocar de jogo com ele aberto fica em tela preta (docs/decisions/0005).
        if (game != open) {
            context.getSystemService(ActivityManager::class.java).killBackgroundProcesses(app.packageName)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        return try {
            context.startActivity(intent)
            open = game
            openedAt = SystemClock.elapsedRealtime()
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private companion object {
        const val FAILED_MILLIS = 20_000L
    }
}
