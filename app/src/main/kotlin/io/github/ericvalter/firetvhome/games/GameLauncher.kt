package io.github.ericvalter.firetvhome.games

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.os.SystemClock
import android.provider.Settings
import io.github.ericvalter.firetvhome.domain.EnhancedPicture
import io.github.ericvalter.firetvhome.domain.Game
import io.github.ericvalter.firetvhome.domain.RetroArch

/**
 * Abre jogos no RetroArch.
 *
 * Com o RetroArch 1.22.2 já aberto em outro jogo, a tela antiga trava ao ser destruída e a nova
 * fica preta. Por isso não usamos FLAG_ACTIVITY_CLEAR_TASK: ao receber um jogo diferente, o
 * próprio RetroArch se encerra, o launcher reaparece e pede o jogo de novo.
 * Detalhes em docs/decisions/0005.
 */
class GameLauncher(private val context: Context, private val setup: RetroArchSetup) {
    private var game: Game? = null
    private var path = ""
    private var enhanced = false
    private var requestedAt = 0L
    private var retriesLeft = 0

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
    fun launch(game: Game, enhanced: Boolean): Boolean {
        // O RetroArch continua de onde parou se receber o mesmo caminho; outra grafia faz ele se
        // encerrar. É preciso quando a última tentativa durou pouco, porque o jogo não abriu, e
        // quando a imagem mudou, porque os ajustes só são lidos na abertura.
        val failedBefore = sinceRequest() < FAILED_MILLIS
        val pictureChanged = enhanced != this.enhanced && EnhancedPicture.appliesTo(game.system)
        path = when {
            game != this.game -> game.path
            !failedBefore && !pictureChanged -> path
            path == game.path -> RetroArch.sameFileOtherPath(game.path)
            else -> game.path
        }
        this.game = game
        this.enhanced = enhanced
        retriesLeft = MAX_RETRIES
        return start()
    }

    /**
     * Chame quando o launcher volta para a frente. Diz se o jogo deve ser pedido de novo,
     * porque o RetroArch se encerrou para trocar de jogo.
     */
    fun shouldRetry(): Boolean = retriesLeft > 0 && sinceRequest() < RETRY_MILLIS

    fun retry(): Boolean {
        retriesLeft--
        return start()
    }

    /** O usuário apertou Home: voltar foi escolha dele. */
    fun cancelRetry() {
        retriesLeft = 0
    }

    private fun sinceRequest() = SystemClock.elapsedRealtime() - requestedAt

    @Suppress("DEPRECATION") // Funciona com o targetSdk 29: docs/decisions/0003
    private fun start(): Boolean {
        val game = game ?: return false
        val app = retroArch() ?: return false
        setup.applyPicture(game.system, enhanced)
        val extras = RetroArch.extras(
            game.copy(path = path),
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
        return try {
            context.startActivity(intent)
            requestedAt = SystemClock.elapsedRealtime()
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private companion object {
        const val MAX_RETRIES = 2
        const val RETRY_MILLIS = 8_000L
        const val FAILED_MILLIS = 20_000L
    }
}
