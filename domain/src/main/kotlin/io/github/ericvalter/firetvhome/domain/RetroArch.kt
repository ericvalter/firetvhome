package io.github.ericvalter.firetvhome.domain

object RetroArch {
    /** Em ordem de preferência: o Fire TV Stick 4K roda apps de 32 bits. */
    val PACKAGES = listOf("com.retroarch.ra32", "com.retroarch")

    // O sufixo do pacote (.ra32) não muda o nome da classe.
    const val ACTIVITY = "com.retroarch.browser.retroactivity.RetroActivityFuture"

    /** Pasta do RetroArch na TV, com a configuração usada pelos jogos abertos pelo launcher. */
    fun folder(storage: String) = "$storage/RetroArch"

    fun configFile(storage: String) = "${folder(storage)}/firetvhome.cfg"

    /** Opções dos núcleos nos jogos abertos pelo launcher. */
    fun optionsFile(storage: String) = "${folder(storage)}/firetvhome-opcoes.cfg"

    /** O mesmo arquivo escrito de outro jeito, para o RetroArch tratar como outro jogo. */
    fun sameFileOtherPath(path: String): String = path.replaceBeforeLast('/', path.substringBeforeLast('/') + "/.")

    /**
     * Os mesmos dados que o RetroArch 1.22.2 passa a si mesmo ao abrir pelo ícone
     * (MainMenuActivity.startRetroActivity). Sem eles, ele não acha as próprias pastas.
     *
     * Só a configuração é outra: a original fica em Android/data, onde o Fire OS não deixa
     * outro app indicar a pasta dos perfis dos controles. Se o arquivo não existir, o RetroArch usa os valores padrão.
     */
    fun extras(game: Game, packageName: String, dataDir: String, apk: String, storage: String): Map<String, String> {
        val external = "$storage/Android/data/$packageName/files"
        return mapOf(
            "ROM" to game.path,
            "LIBRETRO" to "$dataDir/cores/${game.system.core}_libretro_android.so",
            "CONFIGFILE" to configFile(storage),
            "DATADIR" to dataDir,
            "APK" to apk,
            "SDCARD" to storage,
            "EXTERNAL" to external,
        )
    }
}
