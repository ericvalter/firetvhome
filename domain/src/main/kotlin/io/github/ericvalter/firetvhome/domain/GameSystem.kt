package io.github.ericvalter.firetvhome.domain

/**
 * Um console. [folders] são os nomes aceitos para a pasta dele dentro de ROMs;
 * o primeiro é o que aparece nas instruções.
 */
data class GameSystem(
    val name: String,
    val shortName: String,
    val color: Int,
    val core: String,
    val folders: List<String>,
    val extensions: Set<String>,
)

/** Para incluir um console, basta acrescentar uma entrada aqui. */
object SystemCatalog {
    val systems = listOf(
        GameSystem(
            name = "Super Nintendo",
            shortName = "SNES",
            color = 0xFF6D5BD0.toInt(),
            core = "snes9x",
            folders = listOf("snes", "supernintendo"),
            extensions = setOf("sfc", "smc", "fig", "swc", "zip"),
        ),
        GameSystem(
            name = "PlayStation",
            shortName = "PS1",
            color = 0xFF3D7DCC.toInt(),
            core = "pcsx_rearmed",
            folders = listOf("ps1", "psx", "playstation"),
            // Sem .bin: ele é aberto pelo .cue que o acompanha.
            extensions = setOf("cue", "chd", "pbp", "m3u"),
        ),
        GameSystem(
            name = "Nintendo 64",
            shortName = "N64",
            color = 0xFF2E9E5B.toInt(),
            core = "mupen64plus_next_gles3",
            folders = listOf("n64", "nintendo64"),
            extensions = setOf("z64", "n64", "v64", "zip"),
        ),
        GameSystem(
            name = "Mega Drive",
            shortName = "MEGA",
            color = 0xFFC23B3B.toInt(),
            core = "genesis_plus_gx",
            folders = listOf("megadrive", "genesis"),
            extensions = setOf("md", "gen", "smd", "bin", "zip"),
        ),
        GameSystem(
            name = "Arcade",
            shortName = "ARCADE",
            color = 0xFFD9822B.toInt(),
            core = "fbneo",
            folders = listOf("arcade", "fbneo"),
            extensions = setOf("zip"),
        ),
    )
}
