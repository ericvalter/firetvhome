package io.github.ericvalter.firetvhome.domain

/**
 * Imagem melhorada do PlayStation: o dobro da resolução, sem o pontilhado das cores e com os
 * pixels suavizados. Os outros consoles continuam com os pixels nítidos.
 */
object EnhancedPicture {
    fun appliesTo(system: GameSystem) = system.core == "pcsx_rearmed"

    /** Ajustes gerais do RetroArch para abrir um jogo de [system]. */
    fun config(system: GameSystem, on: Boolean, optionsFile: String) = mapOf(
        "video_smooth" to (on && appliesTo(system)).toString(),
        "global_core_options" to "true",
        "core_options_path" to optionsFile,
    )

    /** Opções do núcleo do PlayStation. Desligado, valem os padrões dele. */
    fun coreOptions(on: Boolean) = mapOf(
        "pcsx_rearmed_neon_enhancement_enable" to if (on) "enabled" else "disabled",
        "pcsx_rearmed_dithering" to if (on) "disabled" else "enabled",
    )
}
