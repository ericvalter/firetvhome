package io.github.ericvalter.firetvhome.games

import android.Manifest.permission.WRITE_EXTERNAL_STORAGE
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Environment
import android.util.Log
import io.github.ericvalter.firetvhome.domain.EnhancedPicture
import io.github.ericvalter.firetvhome.domain.GameSystem
import io.github.ericvalter.firetvhome.domain.RetroArch
import io.github.ericvalter.firetvhome.domain.RetroArchConfig
import java.io.File
import java.io.IOException

/**
 * Entrega ao RetroArch os perfis dos controles, que ficam em `retroarch/` neste repositório,
 * e os ajustes de imagem.
 * Só grava o que mudou.
 */
class RetroArchSetup(private val context: Context) {
    val isAllowed: Boolean
        get() = context.checkSelfPermission(WRITE_EXTERNAL_STORAGE) == PERMISSION_GRANTED

    /** Chame fora da thread principal. Se falhar, os jogos abrem do mesmo jeito, com o mapa padrão. */
    @Synchronized
    fun apply() {
        if (!isAllowed) return
        val profiles = File(RetroArch.folder(storage), PROFILES)
        try {
            context.assets.list("$PROFILES/$DRIVER").orEmpty().forEach { name ->
                val profile = context.assets.open("$PROFILES/$DRIVER/$name").use { it.readBytes().decodeToString() }
                write(File(profiles, "$DRIVER/$name"), profile)
            }
            update(RetroArch.configFile(storage), mapOf("joypad_autoconfig_dir" to profiles.path))
        } catch (e: IOException) {
            Log.w("RetroArchSetup", "Perfis dos controles não gravados", e)
        }
    }

    /**
     * Chame logo antes de abrir o jogo: ao se encerrar, o RetroArch pode regravar os dois arquivos
     * com o que estava valendo.
     */
    @Synchronized
    fun applyPicture(system: GameSystem, enhanced: Boolean) {
        if (!isAllowed) return
        val options = RetroArch.optionsFile(storage)
        try {
            update(options, EnhancedPicture.coreOptions(enhanced))
            update(RetroArch.configFile(storage), EnhancedPicture.config(system, enhanced, options))
        } catch (e: IOException) {
            Log.w("RetroArchSetup", "Ajuste de imagem não gravado", e)
        }
    }

    @Suppress("DEPRECATION") // Funciona com o targetSdk 29: docs/decisions/0003
    private val storage: String
        get() = Environment.getExternalStorageDirectory().path

    private fun update(path: String, settings: Map<String, String>) {
        val file = File(path)
        write(file, RetroArchConfig.with(if (file.exists()) file.readText() else "", settings))
    }

    private fun write(file: File, text: String) {
        if (file.exists() && file.readText() == text) return
        file.parentFile?.mkdirs()
        file.writeText(text)
    }

    private companion object {
        const val PROFILES = "autoconfig"
        const val DRIVER = "android"
    }
}
