package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GamesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val scanner = RomScanner(SystemCatalog.systems)

    private fun rom(path: String, text: String = "") = File(temp.root, path).apply {
        parentFile!!.mkdirs()
        writeText(text)
    }

    private fun scan(vararg roots: String) = scanner.scan(roots.map { File(temp.root, it) })
        .map { (system, games) -> system.shortName to games.map { it.title } }

    @Test
    fun `a pasta define o console e arquivos estranhos sao ignorados`() {
        rom("tv/Super Nintendo/b.zip")
        rom("tv/snes/A (USA) [!].SFC")
        rom("tv/n64/c.zip")
        rom("tv/snes/capa.png")
        rom("tv/snes/._A.sfc")
        rom("tv/ps1/disco.bin")
        rom("tv/solto.sfc")

        assertEquals(listOf("SNES" to listOf("A", "b"), "N64" to listOf("c")), scan("tv"))
    }

    @Test
    fun `junta a TV e o pendrive e ignora o que nao existe`() {
        rom("tv/snes/b.sfc")
        rom("usb/snes/a.sfc")
        assertEquals(listOf("SNES" to listOf("a", "b")), scan("tv", "usb", "nada"))
        assertTrue(scan("nada").isEmpty())
    }

    @Test
    fun `os discos reunidos por um m3u aparecem como um jogo so`() {
        rom("tv/ps1/Jogo/Jogo.m3u", "#EXTM3U\nJogo (Disc 1).cue\r\nJogo (Disc 2).cue\n")
        rom("tv/ps1/Jogo/Jogo (Disc 1).cue")
        rom("tv/ps1/Jogo/Jogo (Disc 2).cue")
        rom("tv/ps1/Outro (Disc 1) (Europe).chd")
        assertEquals(listOf("PS1" to listOf("Jogo", "Outro (Disc 1)")), scan("tv"))
    }

    @Test
    fun `nome so com etiquetas continua como esta`() {
        assertEquals("(USA)", GameTitle.of("(USA)"))
    }

    @Test
    fun `pastas de consoles nao se repetem e estao simplificadas`() {
        val folders = SystemCatalog.systems.flatMap { it.folders }
        assertEquals(folders.size, folders.toSet().size)
        folders.forEach { assertTrue(it, it.matches(Regex("[a-z0-9]+"))) }
        SystemCatalog.systems.flatMap { it.extensions }.forEach { assertTrue(it, it.matches(Regex("[a-z0-9]+"))) }
    }

    @Test
    fun `os caminhos sao os do RetroArch instalado`() {
        val game = Game("Jogo", "/sdcard/ROMs/snes/Jogo.sfc", SystemCatalog.systems.first())
        val extras = RetroArch.extras(game, "com.retroarch.ra32", "/data/user/0/com.retroarch.ra32", "/data/app/x/base.apk", "/sdcard")
        assertEquals("/data/user/0/com.retroarch.ra32/cores/snes9x_libretro_android.so", extras["LIBRETRO"])
        assertEquals("/sdcard/RetroArch/firetvhome.cfg", extras["CONFIGFILE"])
        assertEquals("/sdcard/ROMs/snes/Jogo.sfc", extras["ROM"])
    }

    @Test
    fun `so o PlayStation tem a imagem suavizada`() {
        val smooth = SystemCatalog.systems.filter { EnhancedPicture.config(it, true, "/x")["video_smooth"] == "true" }
        assertEquals(listOf("PlayStation"), smooth.map { it.name })
        SystemCatalog.systems.forEach { assertEquals("false", EnhancedPicture.config(it, false, "/x")["video_smooth"]) }
    }

    @Test
    fun `configuracao troca so o ajuste pedido`() {
        assertEquals("a = \"1\"\n", RetroArchConfig.with("", "a", "1"))
        val saved = "aa = \"x\"\na = 2\nb = \"3\"\n"
        val updated = RetroArchConfig.with(saved, "a", "1")
        assertEquals("aa = \"x\"\na = \"1\"\nb = \"3\"\n", updated)
        assertEquals(updated, RetroArchConfig.with(updated, "a", "1"))
    }
}
