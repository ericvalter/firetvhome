package io.github.ericvalter.firetvhome

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import io.github.ericvalter.firetvhome.ui.LauncherTheme
import io.github.ericvalter.firetvhome.ui.PhonePage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
class PhonePageTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `o codigo na tela da TV pode ser lido e leva ao endereco`() {
        val url = "http://192.168.0.10:8765/0123456789abcdef0123456789abcdef/"
        compose.setContent { LauncherTheme { PhonePage(url, onDone = {}, onTurnOff = {}) } }
        compose.onNodeWithText("Pronto").assertIsFocused()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File("build/screenshots/limite-celular.png").apply { parentFile!!.mkdirs() }.outputStream()
            .use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        val source = RGBLuminanceSource(image.width, image.height, pixels)
        assertEquals(url, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
    }
}
