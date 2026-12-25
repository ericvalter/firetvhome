package io.github.ericvalter.firetvhome

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.WRITE_EXTERNAL_STORAGE
import android.Manifest.permission.WRITE_SECURE_SETTINGS
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
import android.annotation.SuppressLint
import android.app.Application
import android.app.Instrumentation
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.Environment
import android.os.Looper
import android.provider.Settings.Secure
import android.view.KeyEvent
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.width
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.ericvalter.firetvhome.apps.ChosenApps
import io.github.ericvalter.firetvhome.home.HomeButtonService
import io.github.ericvalter.firetvhome.photos.PhotoLibrary
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowWindowManagerImpl
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** Roda no Android 11, a versão por trás do Fire OS 8. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
class LauncherTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun installApps() {
        install("Netflix", 0xFFE50914)
        install("Prime Video", 0xFF1A98FF)
        install("Disney+", 0xFF113CCF)
        install("Spotify", 0xFF1DB954)
        install("YouTube", 0xFFFF0000)
        install("HBO Max", 0xFF6A1FD0)
        install("Apple TV", 0xFF8E8E93)
        install("Downloader", 0xFFFF7A00)
    }

    /** O serviço conectado é guardado por processo, e os testes dividem o mesmo. */
    @After
    fun disconnectService() {
        service?.onDestroy()
        HomeButtonService.launcherFocusChanged(false)
        HomeButtonService.launcherPaused()
    }

    private var service: HomeButtonService? = null

    private fun install(label: String, color: Long) {
        val component = ComponentName("teste.${label.lowercase().filter(Char::isLetter)}", "Main")
        val packages = shadowOf(app.packageManager)
        packages.addActivityIfNotPresent(component).nonLocalizedLabel = label
        packages.addActivityIcon(component, icon(label, color))
        packages.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) },
        )
    }

    /** Ícone fictício, só para as imagens de conferência. */
    private fun icon(label: String, color: Long): BitmapDrawable {
        val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() }
        val canvas = Canvas(bitmap)
        canvas.drawRoundRect(0f, 0f, 192f, 192f, 44f, 44f, paint)
        paint.apply {
            this.color = Color.WHITE
            textSize = 120f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(label.take(1), 96f, 138f, paint)
        return BitmapDrawable(app.resources, bitmap)
    }

    private fun launcher(block: (ActivityScenario<MainActivity>) -> Unit) = ActivityScenario.launch(MainActivity::class.java).use {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Netflix"), 10_000)
        block(it)
    }

    /** Mesmo caminho do controle remoto: foco e botão OK. */
    private fun pressOk(text: String) {
        compose.onNodeWithText(text).requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
    }

    /** Aperta uma tecla no que estiver com foco, como o controle faz. */
    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun described(label: String) = compose.onNodeWithContentDescription(label)

    private fun openSettings() {
        described("Ajustes").requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
    }

    private fun assertCentered(label: String) {
        described(label).assertIsFocused()
        val screen = compose.onRoot().getBoundsInRoot()
        val bounds = described(label).getBoundsInRoot()
        assertEquals((screen.width / 2).value, ((bounds.left + bounds.right) / 2).value, 1f)
    }

    /** Imagem em app/build/screenshots, para conferir o visual sem a TV. */
    private fun screenshot(name: String) {
        val file = File("build/screenshots/$name.png")
        file.parentFile!!.mkdirs()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `o app selecionado fica sempre no centro e a fileira da a volta`() = launcher {
        val order = listOf("Netflix", "Prime Video", "Disney+", "Spotify", "YouTube", "HBO Max", "Apple TV", "Jogos")
        order.forEachIndexed { index, label ->
            if (index > 0) press(Key.DirectionRight)
            assertCentered(label)
            if (label == "Netflix" || label == "Spotify") screenshot("inicio-${label.lowercase()}")
        }
        described("Downloader").assertDoesNotExist()
        press(Key.DirectionRight)
        assertCentered("Netflix")
        press(Key.DirectionLeft)
        assertCentered("Jogos")
        screenshot("inicio-jogos")
    }

    private fun rom(path: String) = File(Environment.getExternalStorageDirectory(), "ROMs/$path").apply {
        parentFile!!.mkdirs()
        createNewFile()
    }

    private fun openGames() {
        press(Key.DirectionLeft)
        assertCentered("Jogos")
        press(Key.DirectionCenter)
    }

    private fun installRetroArch() = shadowOf(app.packageManager).installPackage(
        PackageInfo().apply {
            packageName = "com.retroarch.ra32"
            applicationInfo = ApplicationInfo().apply {
                packageName = "com.retroarch.ra32"
                dataDir = "/data/user/0/com.retroarch.ra32"
                sourceDir = "/data/app/ra32/base.apk"
            }
        },
    )

    @Test
    fun `escolhe console e jogo e abre no RetroArch`() {
        installRetroArch()
        listOf("Corrida Maluca (USA)", "Aventura no Mar", "Futebol 96 (Brazil) [!]", "Luta de Rua Turbo - Torneio Especial de Inverno", "Zebra")
            .forEach { rom("snes/$it.sfc") }
        rom("ps1/Discos.chd")
        rom("n64/Kart.z64")
        launcher {
            openGames()
            compose.waitUntilAtLeastOneExists(hasContentDescription("PlayStation"), 10_000)
            assertCentered("Super Nintendo")
            compose.onNodeWithText("5 jogos").assertExists()
            screenshot("jogos-consoles")
            press(Key.DirectionCenter)
            screenshot("jogos-lista")
            press(Key.DirectionRight)
            press(Key.DirectionCenter)

            val first = shadowOf(app).nextStartedActivity
            assertEquals("com.retroarch.ra32", first.component!!.packageName)
            assertEquals(File(Environment.getExternalStorageDirectory(), "ROMs/snes/Corrida Maluca (USA).sfc").path, first.getStringExtra("ROM"))
            assertEquals("/data/user/0/com.retroarch.ra32/cores/snes9x_libretro_android.so", first.getStringExtra("LIBRETRO"))
            // Destruir a tela antiga do RetroArch trava em tela preta.
            assertEquals(0, first.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
    }

    @Test
    fun `abrir Jogos entrega os perfis dos controles ao RetroArch sem perder ajustes`() {
        shadowOf(app).grantPermissions(READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE)
        val folder = File(Environment.getExternalStorageDirectory(), "RetroArch").apply { mkdirs() }
        val config = File(folder, "firetvhome.cfg").apply {
            writeText("video_smooth = \"true\"\njoypad_autoconfig_dir = \"/data/perfis\"\n")
        }
        launcher {
            openGames()
            val expected = "video_smooth = \"true\"\njoypad_autoconfig_dir = \"$folder/autoconfig\"\n"
            compose.waitUntil(10_000) { config.readText() == expected }
            assertEquals(
                File("../retroarch/autoconfig/android").list()!!.sorted(),
                File(folder, "autoconfig/android").list()!!.sorted(),
            )
        }
    }

    private fun ActivityScenario<MainActivity>.returnAfter(time: Duration) {
        moveToState(Lifecycle.State.STARTED)
        ShadowSystemClock.advanceBy(time)
        moveToState(Lifecycle.State.RESUMED)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        compose.waitForIdle()
    }

    private fun startedRom(): String? = shadowOf(app).nextStartedActivity?.getStringExtra("ROM")

    @Test
    fun `pede o jogo de novo quando o RetroArch se encerra para trocar`() {
        installRetroArch()
        val path = rom("snes/Jogo.sfc").path
        launcher {
            openGames()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Super Nintendo"), 10_000)
            press(Key.DirectionCenter)
            press(Key.DirectionCenter)
            assertEquals(path, startedRom())

            it.returnAfter(Duration.ofSeconds(1))
            assertEquals(path, startedRom())

            // Depois de jogar, voltar não reabre nada, e o mesmo jogo continua.
            it.returnAfter(Duration.ofMinutes(5))
            assertNull(startedRom())
            press(Key.DirectionCenter)
            assertEquals(path, startedRom())

            // Se não abriu, a nova tentativa obriga o RetroArch a recomeçar.
            it.returnAfter(Duration.ofSeconds(10))
            assertNull(startedRom())
            press(Key.DirectionCenter)
            assertEquals(path.replace("/Jogo.sfc", "/./Jogo.sfc"), startedRom())
        }
    }

    @Test
    fun `a imagem do PlayStation muda nos ajustes e o jogo recomeca com ela`() {
        installRetroArch()
        shadowOf(app).grantPermissions(WRITE_EXTERNAL_STORAGE)
        val path = rom("ps1/Jogo.cue").path
        rom("snes/Outro.sfc")
        val folder = File(Environment.getExternalStorageDirectory(), "RetroArch").apply { mkdirs() }
        val config = File(folder, "firetvhome.cfg").apply { writeText("video_smooth = \"false\"\nvideo_vsync = \"true\"\n") }
        val options = File(folder, "firetvhome-opcoes.cfg").apply { writeText("snes9x_region = \"auto\"\n") }
        fun assertPicture(smooth: Boolean, enhanced: Boolean) {
            val lines = config.readLines()
            assertEquals(listOf("video_smooth = \"$smooth\""), lines.filter { it.startsWith("video_smooth") })
            assertEquals(true, "video_vsync = \"true\"" in lines)
            assertEquals(true, "core_options_path = \"$options\"" in lines)
            assertEquals(
                listOf(
                    "snes9x_region = \"auto\"",
                    "pcsx_rearmed_neon_enhancement_enable = \"${if (enhanced) "enabled" else "disabled"}\"",
                    "pcsx_rearmed_dithering = \"${if (enhanced) "disabled" else "enabled"}\"",
                ),
                options.readLines(),
            )
        }
        launcher {
            openGames()
            compose.waitUntilAtLeastOneExists(hasContentDescription("PlayStation"), 10_000)
            press(Key.DirectionRight)
            press(Key.DirectionCenter)
            press(Key.DirectionCenter)
            assertEquals(path, startedRom())
            assertPicture(smooth = true, enhanced = true)

            // Ao se encerrar, o RetroArch pode regravar o que estava valendo; a nova tentativa corrige.
            config.writeText(config.readText().replace("video_smooth = \"true\"", "video_smooth = \"false\""))
            it.returnAfter(Duration.ofSeconds(1))
            assertEquals(path, startedRom())
            assertPicture(smooth = true, enhanced = true)
            it.returnAfter(Duration.ofMinutes(5))

            it.onActivity { activity -> Instrumentation().callActivityOnNewIntent(activity, normal) }
            compose.waitForIdle()
            openSettings()
            compose.onNodeWithText("Usar a imagem original").requestFocus()
            screenshot("ajustes-imagem")
            press(Key.DirectionCenter)
            compose.onNodeWithText("Usar a imagem melhorada").assertIsFocused()
            it.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()

            described("Jogos").requestFocus()
            press(Key.DirectionCenter)
            compose.waitUntilAtLeastOneExists(hasContentDescription("PlayStation"), 10_000)
            press(Key.DirectionCenter)
            press(Key.DirectionCenter)
            assertEquals(path.replace("/Jogo.cue", "/./Jogo.cue"), startedRom())
            assertPicture(smooth = false, enhanced = false)
        }
    }

    @Test
    fun `Home logo depois de abrir um jogo nao o abre de novo`() {
        installRetroArch()
        rom("snes/Jogo.sfc")
        launcher {
            openGames()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Super Nintendo"), 10_000)
            press(Key.DirectionCenter)
            press(Key.DirectionCenter)
            startedRom()
            it.moveToState(Lifecycle.State.STARTED)
            it.onActivity { activity -> Instrumentation().callActivityOnNewIntent(activity, normal) }
            it.returnAfter(Duration.ofSeconds(1))
            assertNull(startedRom())
        }
    }

    @Test
    fun `sem RetroArch avisa e nao abre nada`() {
        rom("snes/Jogo.sfc")
        launcher {
            openGames()
            compose.waitUntilAtLeastOneExists(hasText("Falta instalar o RetroArch na TV"), 10_000)
            press(Key.DirectionCenter)
            press(Key.DirectionCenter)
            assertNull(shadowOf(app).nextStartedActivity)
        }
    }

    @Test
    fun `sem jogos explica onde colocar e Voltar retorna para o cartao Jogos`() {
        shadowOf(app).grantPermissions(READ_EXTERNAL_STORAGE)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasContentDescription("Netflix"), 10_000)
            openGames()
            compose.waitUntilAtLeastOneExists(hasText("snes, ps1, n64, megadrive, arcade", substring = true), 10_000)
            screenshot("jogos-vazio")
            it.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
            assertCentered("Jogos")
        }
    }

    @Test
    fun `quem ja tinha escolhido apps ganha Jogos e Xbox uma vez`() {
        app.getSharedPreferences("apps_escolhidos", 0).edit().putString("pacotes", "teste.netflix").commit()
        assertEquals(listOf("teste.netflix", "jogos", "gamepass.fire.tv"), ChosenApps(app).load())
        ChosenApps(app).save(listOf("teste.netflix"))
        assertEquals(listOf("teste.netflix"), ChosenApps(app).load())
    }

    @Test
    fun `quem ja conhecia Jogos ganha so o Xbox, sem repetir`() {
        val prefs = app.getSharedPreferences("apps_escolhidos", 0)
        prefs.edit().putBoolean("conhece_jogos", true).putString("pacotes", "teste.netflix").commit()
        assertEquals(listOf("teste.netflix", "gamepass.fire.tv"), ChosenApps(app).load())
        prefs.edit().putString("pacotes", "gamepass.fire.tv\nteste.netflix").commit()
        assertEquals(listOf("gamepass.fire.tv", "teste.netflix"), ChosenApps(app).load())
    }

    @Test
    fun `Xbox instalado aparece no carrossel e abre`() {
        install("Xbox", 0xFF107C10)
        launcher {
            repeat(7) { press(Key.DirectionRight) }
            assertCentered("Xbox")
            screenshot("inicio-xbox")
            press(Key.DirectionCenter)
            assertEquals(ComponentName("teste.xbox", "Main"), shadowOf(app).nextStartedActivity.component)
        }
    }

    @Test
    fun `OK abre o app do centro`() = launcher {
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        assertEquals(ComponentName("teste.primevideo", "Main"), shadowOf(app).nextStartedActivity.component)
    }

    @Test
    fun `sobe ate Ajustes e desce de volta para o mesmo app`() = launcher {
        repeat(2) { press(Key.DirectionRight) }
        press(Key.DirectionUp)
        described("Ajustes").assertIsFocused()
        screenshot("engrenagem")
        press(Key.DirectionDown)
        assertCentered("Disney+")
    }

    @Test
    fun `escolher aplicativos muda a tela inicial e fica guardado`() {
        launcher {
            openSettings()
            pressOk("Escolher aplicativos")
            compose.waitForIdle()
            screenshot("escolher-aplicativos")
            pressOk("Downloader")
            pressOk("Netflix")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasContentDescription("Prime Video"), 10_000)
            described("Netflix").assertDoesNotExist()
            press(Key.DirectionLeft)
            assertCentered("Downloader")
        }
    }

    @Test
    fun `com poucos apps a fileira nao se repete`() {
        ChosenApps(app).save(listOf("teste.netflix", "teste.spotify"))
        launcher {
            assertCentered("Netflix")
            press(Key.DirectionLeft)
            assertCentered("Netflix")
            press(Key.DirectionRight)
            press(Key.DirectionRight)
            assertCentered("Spotify")
        }
    }

    @Test
    fun `sem nenhum app escolhido explica o que fazer`() {
        ChosenApps(app).save(emptyList())
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasText("Nenhum aplicativo escolhido"), 10_000)
        }
    }

    @Test
    fun `sem a permissao os ajustes explicam o que fazer`() = launcher {
        openSettings()
        compose.onNodeWithText("WRITE_SECURE_SETTINGS", substring = true).assertExists()
        compose.onNodeWithText("Usar o botão Home").assertDoesNotExist()
    }

    @Test
    fun `liga e desliga o botao Home preservando outros servicos`() {
        shadowOf(app).grantPermissions(WRITE_SECURE_SETTINGS)
        Secure.putString(app.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES, "outro/.Servico")
        fun services() = Secure.getString(app.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES)

        launcher {
            openSettings()
            pressOk("Usar o botão Home")
            compose.onNodeWithText("Não usar o botão Home").assertExists()
            assertNotEquals("outro/.Servico", services())
            screenshot("ajustes")

            pressOk("Não usar o botão Home")
            compose.waitForIdle()
            assertEquals("outro/.Servico", services())
        }
    }

    /** Paisagem desenhada, para não versionar fotos de verdade. */
    private fun samplePhoto(name: String, sky: Int, width: Int = 1920, height: Int = 1080) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = LinearGradient(0f, 0f, 0f, h, sky, 0xFFFFE0B0.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.color = 0xFFFFF3D0.toInt()
        canvas.drawCircle(w * 0.75f, h * 0.35f, h * 0.09f, paint)
        paint.color = 0xFF2F5D50.toInt()
        canvas.drawOval(-w * 0.2f, h * 0.6f, w * 0.7f, h * 1.5f, paint)
        paint.color = 0xFF24483F.toInt()
        canvas.drawOval(w * 0.35f, h * 0.68f, w * 1.3f, h * 1.6f, paint)
        paint.color = 0xFF1B2A33.toInt()
        for (x in listOf(0.27f, 0.33f)) {
            canvas.drawCircle(w * x, h * 0.42f, h * 0.045f, paint)
            canvas.drawRoundRect(w * x - h * 0.05f, h * 0.47f, w * x + h * 0.05f, h * 0.72f, 40f, 40f, paint)
        }
        val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "FireTVHome")
        folder.mkdirs()
        File(folder, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private fun withPhotos(intent: Intent, block: (ActivityScenario<MainActivity>) -> Unit) {
        shadowOf(app).grantPermissions(READ_EXTERNAL_STORAGE)
        ActivityScenario.launch<MainActivity>(intent).use {
            compose.waitUntilAtLeastOneExists(hasContentDescription("Netflix"), 10_000)
            block(it)
        }
    }

    /** O relógio grande só existe com a foto em destaque. */
    private fun assertControls(visible: Boolean) =
        compose.onAllNodesWithTag("relogio-grande").assertCountEquals(if (visible) 0 else 1)

    private fun waitForPhoto() {
        compose.waitUntilAtLeastOneExists(hasTestTag("foto"), 10_000)
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
    }

    @SuppressLint("RestrictedApi") // Alarme falso: é um método público de Activity.
    private fun ActivityScenario<MainActivity>.sendKey(code: Int) {
        onActivity {
            it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
    }

    private val normal = Intent(app, MainActivity::class.java)
    private val onBoot = Intent(normal).putExtra(MainActivity.EXTRA_RESTING, true)

    @Test
    fun `ao ligar mostra a foto e a primeira tecla so traz os apps`() {
        samplePhoto("praia.jpg", 0xFF4A90C8.toInt())
        withPhotos(onBoot) {
            waitForPhoto()
            screenshot("foto-parada")
            assertControls(visible = false)

            it.sendKey(KeyEvent.KEYCODE_DPAD_CENTER)
            screenshot("foto-com-apps")
            assertControls(visible = true)
            assertNull(shadowOf(app).nextStartedActivity)
        }
    }

    @Test
    fun `sem mexer no controle volta para a foto`() {
        samplePhoto("campo.jpg", 0xFF7A5AA8.toInt())
        withPhotos(normal) {
            waitForPhoto()
            assertControls(visible = true)
            compose.mainClock.advanceTimeBy(33_000)
            compose.waitForIdle()
            assertControls(visible = false)
        }
    }

    @Test
    fun `a foto troca tambem com os apps na tela`() {
        samplePhoto("azul.jpg", 0xFF2060E0.toInt())
        samplePhoto("vermelha.jpg", 0xFFE03020.toInt())
        fun skyIsRed() = compose.onRoot().captureToImage().asAndroidBitmap().getPixel(20, 20)
            .let { Color.red(it) > Color.blue(it) }
        withPhotos(normal) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(5))
            waitForPhoto()
            val before = skyIsRed()
            compose.mainClock.advanceTimeBy(18_500)
            // O arquivo é lido fora do relógio de teste.
            compose.waitUntil(10_000) {
                compose.mainClock.advanceTimeBy(200)
                skyIsRed() != before
            }
            assertControls(visible = true)
        }
    }

    @Test
    fun `foto em pe aparece inteira e arquivo estragado e ignorado`() {
        samplePhoto("retrato.jpg", 0xFFC86A4A.toInt(), width = 1080, height = 1620)
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "FireTVHome/ruim.jpg")
            .writeText("isto não é uma foto")
        withPhotos(onBoot) {
            waitForPhoto()
            screenshot("foto-em-pe")
        }
    }

    @Test
    fun `foto grande de celular e reduzida para o tamanho da tela`() {
        samplePhoto("deitada.jpg", Color.BLUE, width = 4000, height = 3000)
        samplePhoto("em-pe.jpg", Color.BLUE, width = 3000, height = 4000)
        shadowOf(app).grantPermissions(READ_EXTERNAL_STORAGE)
        val library = PhotoLibrary(app)
        val sizes = library.list().map { file -> library.load(file)!!.sharp.let { it.width to it.height } }
        assertEquals(listOf(1920 to 1440, 810 to 1080), sizes)
    }

    @Test
    fun `sem fotos a tela nunca some`() = withPhotos(onBoot) {
        compose.mainClock.advanceTimeBy(60_000)
        compose.waitForIdle()
        assertControls(visible = true)
    }

    @Test
    fun `ajustes contam as fotos ou pedem a permissao`() {
        samplePhoto("a.jpg", Color.BLUE)
        samplePhoto("b.jpg", Color.GREEN)
        launcher {
            openSettings()
            compose.onNodeWithText("Permitir fotos").assertExists()
        }
        withPhotos(normal) {
            openSettings()
            compose.waitUntilAtLeastOneExists(hasText("2 fotos", substring = true), 10_000)
        }
    }

    @Test
    fun `servico reconectado muito depois de ligar a TV nao abre nada`() {
        HomeButtonService.launcherFocusChanged(false)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(10))
        updatedAgo(minutes = 10)
        connectedService()
        assertNull(shadowOf(app).nextStartedActivity)
        assertEquals(0, coverCount())
    }

    private fun updatedAgo(minutes: Long) {
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).lastUpdateTime =
            System.currentTimeMillis() - Duration.ofMinutes(minutes).toMillis()
    }

    @Test
    fun `depois de atualizar o app abre sozinho`() {
        HomeButtonService.launcherFocusChanged(false)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(10))
        updatedAgo(minutes = 0)
        connectedService()
        assertEquals(ComponentName(app, MainActivity::class.java), shadowOf(app).nextStartedActivity.component)
    }

    private fun connectedService(): HomeButtonService {
        val service = Robolectric.setupService(HomeButtonService::class.java)
        this.service = service
        service.onServiceConnected()
        return service
    }

    private fun coverCount(): Int {
        val windows = app.getSystemService(WindowManager::class.java)
        return Shadow.extract<ShadowWindowManagerImpl>(windows).views
            .count { (it.layoutParams as? WindowManager.LayoutParams)?.type == TYPE_ACCESSIBILITY_OVERLAY }
    }

    @Test
    fun `ao ligar a TV abre o launcher e a cobertura sai quando ele aparece`() {
        HomeButtonService.launcherFocusChanged(false)
        connectedService()
        assertEquals(ComponentName(app, MainActivity::class.java), shadowOf(app).nextStartedActivity.component)
        assertEquals(1, coverCount())

        launcher {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            assertEquals(0, coverCount())
        }
    }

    @Test
    fun `a cobertura sai sozinha se o launcher nao abrir`() {
        HomeButtonService.launcherFocusChanged(false)
        connectedService()
        assertEquals(1, coverCount())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(6))
        assertEquals(0, coverCount())
    }

    @Test
    fun `a cobertura espera o launcher ser desenhado, nao so receber o foco`() = launcher { scenario ->
        scenario.moveToState(Lifecycle.State.STARTED)
        HomeButtonService.launcherFocusChanged(false)
        connectedService()
        assertEquals(1, coverCount())
        HomeButtonService.launcherFocusChanged(true)
        assertEquals(1, coverCount())
        scenario.moveToState(Lifecycle.State.RESUMED)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertEquals(0, coverCount())
    }

    @Test
    fun `ligar o botao Home com o launcher na frente nao reabre a tela`() {
        HomeButtonService.launcherFocusChanged(true)
        connectedService()
        assertNull(shadowOf(app).nextStartedActivity)
        assertEquals(0, coverCount())
    }

    @Test
    fun `tela inicial da Amazon chama o launcher, salvo quando o usuario pediu por ela`() {
        val service = connectedService()
        shadowOf(app).clearNextStartedActivities()
        fun show(name: String) = service.onAccessibilityEvent(
            AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
                packageName = "com.amazon.tv.launcher"
                className = "com.amazon.tv.launcher.ui.$name"
            },
        )
        val launcher = ComponentName(app, MainActivity::class.java)

        show("Outra")
        assertNull(shadowOf(app).nextStartedActivity)
        show("HomeActivity_vNext")
        assertEquals(launcher, shadowOf(app).nextStartedActivity.component)

        HomeButtonService.pause()
        show("HomeActivity_vNext")
        assertNull(shadowOf(app).nextStartedActivity)

        ShadowSystemClock.advanceBy(Duration.ofSeconds(6))
        show("HomeActivity_vNext")
        assertEquals(launcher, shadowOf(app).nextStartedActivity.component)
    }

    private fun HomeButtonService.homeKey(action: Int) = onKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_HOME))

    @Test
    fun `Home com o launcher na frente e segurado e nao cobre a tela`() {
        HomeButtonService.launcherFocusChanged(true)
        val service = connectedService()
        assertEquals(true, service.homeKey(KeyEvent.ACTION_DOWN))
        assertEquals(ComponentName(app, MainActivity::class.java), shadowOf(app).nextStartedActivity.component)
        assertEquals(true, service.homeKey(KeyEvent.ACTION_UP))
        assertEquals(0, coverCount())
        assertEquals(false, service.onKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
    }

    @Test
    fun `Home dentro de outro app segue para o sistema`() {
        HomeButtonService.launcherFocusChanged(true)
        val service = connectedService()
        HomeButtonService.launcherFocusChanged(false)
        assertEquals(false, service.homeKey(KeyEvent.ACTION_DOWN))
        // O launcher pode aparecer antes de o botão ser solto.
        HomeButtonService.launcherFocusChanged(true)
        assertEquals(false, service.homeKey(KeyEvent.ACTION_UP))
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test
    fun `Home curto em outro app cobre a tela e abre o launcher, Home longo nao`() {
        ShadowSystemClock.advanceBy(Duration.ofMinutes(10))
        updatedAgo(minutes = 10)
        val service = connectedService()
        fun release(heldMillis: Long) = service.onKeyEvent(
            KeyEvent(1_000, 1_000 + heldMillis, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_HOME, 0),
        )
        assertEquals(false, service.homeKey(KeyEvent.ACTION_DOWN))
        assertEquals(false, release(heldMillis = 900))
        assertEquals(0, coverCount())

        assertEquals(false, service.homeKey(KeyEvent.ACTION_DOWN))
        assertEquals(false, release(heldMillis = 80))
        assertEquals(1, coverCount())
        assertNull(shadowOf(app).nextStartedActivity)
        // A tela da Amazon já estava na frente, então nenhum aviso chegou.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertEquals(ComponentName(app, MainActivity::class.java), shadowOf(app).nextStartedActivity.component)
    }

    @Test
    fun `so filtra teclas de outros apps depois de saber que a TV entrega o Home`() {
        HomeButtonService.launcherFocusChanged(false)
        val service = connectedService()
        val info = connectToSystem(service)
        fun filtering() = info().flags and FLAG_REQUEST_FILTER_KEY_EVENTS != 0
        assertEquals(false, filtering())
        HomeButtonService.launcherFocusChanged(true)
        assertEquals(true, filtering())
        HomeButtonService.launcherFocusChanged(false)
        assertEquals(false, filtering())

        HomeButtonService.launcherFocusChanged(true)
        service.homeKey(KeyEvent.ACTION_DOWN)
        service.homeKey(KeyEvent.ACTION_UP)
        HomeButtonService.launcherFocusChanged(false)
        assertEquals(true, filtering())
    }

    /** Faz o papel do sistema, que guarda a configuração do serviço. Devolve como lê-la. */
    private fun connectToSystem(service: HomeButtonService): () -> AccessibilityServiceInfo {
        var info = AccessibilityServiceInfo()
        val type = Class.forName("android.accessibilityservice.IAccessibilityServiceConnection")
        val system = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            when (method.name) {
                "getServiceInfo" -> info
                "setServiceInfo" -> null.also { info = args[0] as AccessibilityServiceInfo }
                else -> null
            }
        }
        ReflectionHelpers.setField(AccessibilityService::class.java, service, "mConnectionId", 1)
        ReflectionHelpers.callStaticMethod<Unit>(
            Class.forName("android.view.accessibility.AccessibilityInteractionClient"),
            "addConnection",
            ClassParameter.from(Int::class.javaPrimitiveType, 1),
            ClassParameter.from(type, system),
        )
        return { info }
    }

    /** O Android avisa a tela que o usuário saiu e depois tira o foco dela. */
    private fun ActivityScenario<MainActivity>.leave() {
        onActivity {
            Instrumentation().callActivityOnUserLeaving(it)
            it.onWindowFocusChanged(false)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `sair pelo Home cobre a tela da Amazon por pouco tempo`() = launcher { scenario ->
        scenario.onActivity { it.onWindowFocusChanged(true) }
        connectedService()
        scenario.leave()
        assertEquals(1, coverCount())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertEquals(0, coverCount())
    }

    @Test
    fun `abrir um app pelo launcher nao cobre a tela`() = launcher { scenario ->
        scenario.onActivity { it.onWindowFocusChanged(true) }
        connectedService()
        press(Key.DirectionCenter)
        assertEquals("teste.netflix", shadowOf(app).nextStartedActivity.component?.packageName)
        scenario.leave()
        assertEquals(0, coverCount())
    }
}
