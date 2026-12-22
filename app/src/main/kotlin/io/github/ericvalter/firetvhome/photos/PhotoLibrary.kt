package io.github.ericvalter.firetvhome.photos

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Environment
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import io.github.ericvalter.firetvhome.domain.Blur
import java.io.File
import java.io.IOException

/** A foto nítida e a versão desfocada que fica atrás dos apps. */
class Photo(val sharp: ImageBitmap, val blurred: ImageBitmap) {
    /** Fotos em pé aparecem inteiras, com a própria foto desfocada preenchendo os lados. */
    val fillsScreen: Boolean = fillsScreen(sharp.width, sharp.height)

    companion object {
        fun fillsScreen(width: Int, height: Int): Boolean = width >= height * 1.2f
    }
}

/** Lê as fotos guardadas na TV. Elas nunca saem do aparelho: o app não tem acesso à internet. */
class PhotoLibrary(private val context: Context) {
    val folder: File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), FOLDER)

    val isAllowed: Boolean
        get() = context.checkSelfPermission(READ_EXTERNAL_STORAGE) == PERMISSION_GRANTED

    /** Inclui subpastas. Chame fora da thread principal. */
    fun list(): List<File> =
        if (!isAllowed) emptyList()
        else folder.walkTopDown().filter { it.isFile && it.extension.lowercase() in EXTENSIONS }.sorted().toList()

    /** Devolve nulo se o arquivo não for uma imagem que a TV entende. Chame fora da thread principal. */
    fun load(file: File): Photo? = try {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            // Cobre a tela sem carregar os muitos megapixels de uma foto de celular.
            // Uma foto em pé só precisa caber na altura, o que gasta bem menos memória.
            val toWidth = WIDTH / info.size.width
            val toHeight = HEIGHT / info.size.height
            val fills = Photo.fillsScreen(info.size.width, info.size.height)
            val scale = (if (fills) maxOf(toWidth, toHeight) else minOf(toWidth, toHeight))
                .coerceAtMost(MAX_SIDE / maxOf(info.size.width, info.size.height))
                .coerceAtMost(1f)
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1),
            )
        }
        Photo(bitmap.asImageBitmap(), blur(bitmap).asImageBitmap())
    } catch (e: IOException) {
        Log.w(TAG, "Foto ignorada: ${file.name}", e)
        null
    } catch (e: RuntimeException) {
        // O decodificador do aparelho pode recusar um arquivo de outras formas.
        Log.w(TAG, "Foto ignorada: ${file.name}", e)
        null
    } catch (e: OutOfMemoryError) {
        // Melhor ficar sem esta foto do que fechar a tela inicial.
        Log.w(TAG, "Sem memória para a foto: ${file.name}", e)
        null
    }

    private fun blur(bitmap: Bitmap): Bitmap {
        val width = BLUR_WIDTH
        val height = (width * bitmap.height / bitmap.width).coerceIn(1, BLUR_WIDTH * 3)
        val pixels = IntArray(width * height)
        bitmap.scale(width, height).getPixels(pixels, 0, width, 0, 0, width, height)
        Blur.apply(pixels, width, height, radius = BLUR_RADIUS)
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private companion object {
        const val TAG = "PhotoLibrary"
        const val FOLDER = "FireTVHome"
        const val WIDTH = 1920f
        const val HEIGHT = 1080f
        const val MAX_SIDE = 2560f

        // Desfoque leve: a foto continua reconhecível atrás dos apps.
        // Aumentar a largura ou diminuir o raio desfoca menos.
        const val BLUR_WIDTH = 480
        const val BLUR_RADIUS = 2
        val EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")
    }
}
