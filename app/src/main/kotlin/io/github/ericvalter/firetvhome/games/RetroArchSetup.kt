package io.github.ericvalter.firetvhome.games

import android.Manifest.permission.WRITE_EXTERNAL_STORAGE
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Environment
import android.util.Log
import io.github.ericvalter.firetvhome.domain.RetroArch
import io.github.ericvalter.firetvhome.domain.RetroArchConfig
import java.io.File
import java.io.IOException

/**
 * Entrega ao RetroArch os perfis dos controles, que ficam em `retroarch/` neste repositório.
 * Só grava o que mudou.
 */
class RetroArchSetup(private val context: Context) {
    val isAllowed: Boolean
        get() = context.checkSelfPermission(WRITE_EXTERNAL_STORAGE) == PERMISSION_GRANTED

    /** Chame fora da thread principal. Se falhar, os jogos abrem do mesmo jeito, com o mapa padrão. */
    @Suppress("DEPRECATION") // Funciona com o targetSdk 29: docs/decisions/0003
    fun apply() {
        if (!isAllowed) return
        val storage = Environment.getExternalStorageDirectory().path
        val profiles = File(RetroArch.folder(storage), PROFILES)
        try {
            context.assets.list("$PROFILES/$DRIVER").orEmpty().forEach { name ->
                val profile = context.assets.open("$PROFILES/$DRIVER/$name").use { it.readBytes().decodeToString() }
                write(File(profiles, "$DRIVER/$name"), profile)
            }
            val config = File(RetroArch.configFile(storage))
            val saved = if (config.exists()) config.readText() else ""
            write(config, RetroArchConfig.with(saved, "joypad_autoconfig_dir", profiles.path))
        } catch (e: IOException) {
            Log.w("RetroArchSetup", "Perfis dos controles não gravados", e)
        }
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
