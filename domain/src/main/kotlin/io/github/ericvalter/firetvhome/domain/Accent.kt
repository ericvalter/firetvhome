package io.github.ericvalter.firetvhome.domain

/** Cor que representa uma imagem, para iluminar o fundo da tela. */
object Accent {
    private const val DEFAULT = 0xFF3A6EA5.toInt()

    /** Média dos pixels ARGB, com peso maior para cores vivas. Cinzas usam a cor padrão. */
    fun of(pixels: IntArray): Int {
        var weights = 0.0
        var red = 0.0
        var green = 0.0
        var blue = 0.0
        for (pixel in pixels) {
            val alpha = (pixel ushr 24) / 255.0
            val r = pixel shr 16 and 0xFF
            val g = pixel shr 8 and 0xFF
            val b = pixel and 0xFF
            val vividness = (maxOf(r, g, b) - minOf(r, g, b)) / 255.0
            val weight = alpha * vividness * vividness
            weights += weight
            red += r * weight
            green += g * weight
            blue += b * weight
        }
        if (pixels.isEmpty() || weights / pixels.size < 0.005) return DEFAULT
        fun channel(sum: Double) = (sum / weights).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
    }
}
