package io.github.ericvalter.firetvhome.domain

/** Desfoque por médias. O Android 11 não tem um pronto; em imagens pequenas é instantâneo. */
object Blur {
    /** Desfoca pixels ARGB opacos no próprio vetor. */
    fun apply(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int = 3) {
        require(pixels.size == width * height)
        val buffer = IntArray(maxOf(width, height))
        repeat(passes) {
            for (y in 0 until height) line(pixels, y * width, 1, width, radius, buffer)
            for (x in 0 until width) line(pixels, x, width, height, radius, buffer)
        }
    }

    /** Janela deslizante; nas bordas repete o último pixel. */
    private fun line(pixels: IntArray, start: Int, step: Int, length: Int, radius: Int, buffer: IntArray) {
        fun at(i: Int) = pixels[start + i.coerceIn(0, length - 1) * step]
        val size = 2 * radius + 1
        var red = 0
        var green = 0
        var blue = 0
        for (i in -radius..radius) {
            val p = at(i)
            red += p shr 16 and 0xFF
            green += p shr 8 and 0xFF
            blue += p and 0xFF
        }
        for (i in 0 until length) {
            buffer[i] = (0xFF shl 24) or (red / size shl 16) or (green / size shl 8) or (blue / size)
            val old = at(i - radius)
            val new = at(i + radius + 1)
            red += (new shr 16 and 0xFF) - (old shr 16 and 0xFF)
            green += (new shr 8 and 0xFF) - (old shr 8 and 0xFF)
            blue += (new and 0xFF) - (old and 0xFF)
        }
        for (i in 0 until length) pixels[start + i * step] = buffer[i]
    }
}
