package io.github.ericvalter.firetvhome.games

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.provider.Settings
import io.github.ericvalter.firetvhome.domain.Game
import io.github.ericvalter.firetvhome.domain.RetroArch

class GameLauncher(private val context: Context) {
    private var lastPath: String? = null

    val isRetroArchInstalled: Boolean
        get() = retroArch() != null

    private fun retroArch(): ApplicationInfo? = RetroArch.PACKAGES.firstNotNullOfOrNull {
        try {
            context.packageManager.getApplicationInfo(it, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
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
        // O mesmo jogo continua de onde parou. Para trocar de jogo é preciso encerrar o anterior;
        // sem isso, o RetroArch só fecha e volta para o launcher.
        if (game.path != lastPath) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return try {
            context.startActivity(intent)
            lastPath = game.path
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
