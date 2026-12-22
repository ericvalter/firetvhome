package io.github.ericvalter.firetvhome.games

import android.content.Context
import android.os.Environment
import io.github.ericvalter.firetvhome.domain.Game
import io.github.ericvalter.firetvhome.domain.GameSystem
import io.github.ericvalter.firetvhome.domain.RomScanner
import io.github.ericvalter.firetvhome.domain.SystemCatalog
import java.io.File

/** Jogos na pasta ROMs da TV e de um pendrive. */
class GameLibrary(private val context: Context) {
    private val scanner = RomScanner(SystemCatalog.systems)

    /** Chame fora da thread principal. */
    fun list(): Map<GameSystem, List<Game>> = scanner.scan(roots())

    @Suppress("DEPRECATION") // Funciona com o targetSdk 29: docs/decisions/0003
    private fun roots(): List<File> {
        // O Android devolve <armazenamento>/Android/data/<pacote>/files para cada um, pendrive incluído.
        val volumes = context.getExternalFilesDirs(null).filterNotNull().map { File(it.path.substringBefore("/Android/data/")) }
        return (listOf(Environment.getExternalStorageDirectory()) + volumes).distinct().map { File(it, FOLDER) }
    }

    private companion object {
        const val FOLDER = "ROMs"
    }
}
