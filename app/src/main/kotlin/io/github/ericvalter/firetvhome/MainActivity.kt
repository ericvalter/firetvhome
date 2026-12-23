package io.github.ericvalter.firetvhome

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.WRITE_EXTERNAL_STORAGE
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ericvalter.firetvhome.apps.ChosenApps
import io.github.ericvalter.firetvhome.apps.InstalledApps
import io.github.ericvalter.firetvhome.domain.AppCatalog
import io.github.ericvalter.firetvhome.domain.AppEntry
import io.github.ericvalter.firetvhome.domain.AppSelection
import io.github.ericvalter.firetvhome.domain.Game
import io.github.ericvalter.firetvhome.domain.GameSystem
import io.github.ericvalter.firetvhome.domain.HomeRedirect
import io.github.ericvalter.firetvhome.games.GameLauncher
import io.github.ericvalter.firetvhome.games.GameLibrary
import io.github.ericvalter.firetvhome.games.PictureChoice
import io.github.ericvalter.firetvhome.games.RetroArchSetup
import io.github.ericvalter.firetvhome.home.HomeButtonService
import io.github.ericvalter.firetvhome.home.HomeButtonSwitch
import io.github.ericvalter.firetvhome.limit.LimitStore
import io.github.ericvalter.firetvhome.limit.TimeLimitService
import io.github.ericvalter.firetvhome.photos.Photo
import io.github.ericvalter.firetvhome.photos.PhotoLibrary
import io.github.ericvalter.firetvhome.photos.rememberSlideshow
import io.github.ericvalter.firetvhome.remote.RemoteControl
import io.github.ericvalter.firetvhome.ui.AppPickerScreen
import io.github.ericvalter.firetvhome.ui.GameListScreen
import io.github.ericvalter.firetvhome.ui.GamesScreen
import io.github.ericvalter.firetvhome.ui.HomeScreen
import io.github.ericvalter.firetvhome.ui.LauncherTheme
import io.github.ericvalter.firetvhome.ui.SettingsScreen
import io.github.ericvalter.firetvhome.ui.TimeLimitScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class Screen { HOME, SETTINGS, PICKER, TIME_LIMIT, GAMES, GAME_LIST }

private const val REST_AFTER_MILLIS = 30_000L

/** Depois de uma tecla, os apps ainda podem estar deslizando. */
private const val MOVING_MILLIS = 1_500L
private const val RETRY_DELAY_MILLIS = 400L

class MainActivity : ComponentActivity() {
    private val apps by lazy { InstalledApps(this) }
    private val chosen by lazy { ChosenApps(this) }
    private val homeSwitch by lazy { HomeButtonSwitch(this) }
    private val limitSwitch by lazy { HomeButtonSwitch(this, TimeLimitService::class.java) }
    private val limitStore by lazy { LimitStore.of(this) }

    private var installed by mutableStateOf<List<AppEntry>?>(null)
    private var saved by mutableStateOf<List<String>?>(null)
    private var selected by mutableStateOf<String?>(null)
    private var screen by mutableStateOf(Screen.HOME)
    private val library by lazy { PhotoLibrary(this) }
    private var photos by mutableStateOf<List<File>>(emptyList())
    private var storageAllowed by mutableStateOf(false)
    private val askStorage = registerForActivityResult(RequestPermission()) { allowed ->
        if (!allowed) warn("Permissão negada. Dá para liberar nas configurações do Fire TV.")
    }

    /** Quem já deixou ler os arquivos não vê outra pergunta: o Android trata as duas como uma só. */
    private val askToWrite = registerForActivityResult(RequestPermission()) { applyRetroArchSetup() }

    private val retroArchSetup by lazy { RetroArchSetup(this) }
    private val gameLibrary by lazy { GameLibrary(this) }
    private val gameLauncher by lazy { GameLauncher(this, retroArchSetup) }
    private val pictureChoice by lazy { PictureChoice(this) }
    private var enhancedPicture by mutableStateOf(false)
    private var games by mutableStateOf<Map<GameSystem, List<Game>>?>(null)
    private var gameSystem by mutableStateOf<GameSystem?>(null)
    private var retroArchInstalled by mutableStateOf(false)

    /** Parado: só a foto e o relógio. Qualquer tecla traz os apps de volta. */
    private var resting by mutableStateOf(false)
    private var lastKey by mutableLongStateOf(0L)
    private var wakingKey: Int? = null

    /** O próprio launcher abriu outra tela; não foi o botão Home. */
    private var leavingOnPurpose = false

    private var homeOn by mutableStateOf(false)
    private var homeAllowed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) resting = intent.getBooleanExtra(EXTRA_RESTING, false)
        setContent {
            LauncherTheme {
                // Como tela inicial, Voltar não tem para onde ir.
                BackHandler(enabled = screen != Screen.HOME || homeOn) {
                    screen = when (screen) {
                        Screen.PICKER -> Screen.SETTINGS
                        Screen.GAME_LIST -> Screen.GAMES
                        else -> Screen.HOME
                    }
                }
                val showingPhotos = resting && screen == Screen.HOME && photos.isNotEmpty()
                val photo by rememberSlideshow(library, photos) { SystemClock.uptimeMillis() - lastKey < MOVING_MILLIS }
                RestTimer()
                installed?.let { Content(it, photo, showingPhotos && photo != null) }
            }
        }
    }

    @Composable
    private fun RestTimer() {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lastKey, screen, photos) {
            if (screen != Screen.HOME || photos.isEmpty()) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(REST_AFTER_MILLIS)
                resting = true
            }
        }
    }

    /** A tecla que acorda a tela não faz mais nada, para não abrir um app que não se via. */
    @SuppressLint("RestrictedApi") // Alarme falso: é um método público de Activity.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (BuildConfig.DEBUG) logKey(event)
        val wasResting = resting && screen == Screen.HOME && photos.isNotEmpty()
        if (event.action == KeyEvent.ACTION_DOWN) {
            lastKey = event.eventTime
            resting = false
            if (wasResting) wakingKey = event.keyCode
        }
        if (event.keyCode == wakingKey) {
            if (event.action == KeyEvent.ACTION_UP) wakingKey = null
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    /** Mostra no logcat o que a TV entrega de cada botão, para acertar os perfis do RetroArch. */
    private fun logKey(event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return
        val source = Integer.toHexString(event.source)
        Log.i(
            "Controle",
            "${KeyEvent.keyCodeToString(event.keyCode)} (${event.keyCode}) linux=${event.scanCode} " +
                "aparelho=${event.deviceId} \"${event.device?.name}\" origem=0x$source",
        )
    }

    @Composable
    private fun Content(installed: List<AppEntry>, photo: Photo?, resting: Boolean): Any? = when (screen) {
        Screen.HOME -> HomeScreen(
            entries = AppSelection.visible(installed, saved),
            selected = selected,
            apps = apps,
            photo = photo,
            resting = resting,
            onSelect = { selected = it.packageName },
            onOpen = ::openApp,
            onOpenSettings = { screen = Screen.SETTINGS },
        )
        Screen.SETTINGS -> SettingsScreen(
            version = "${BuildConfig.VERSION_NAME} (${BuildConfig.COMMIT})",
            packageName = packageName,
            homeAllowed = homeAllowed,
            homeOn = homeOn,
            enhancedPicture = enhancedPicture,
            photosAllowed = storageAllowed,
            photoCount = photos.size,
            onAllowPhotos = ::requestStorage,
            onPickApps = { screen = Screen.PICKER },
            onOpenTimeLimit = ::openTimeLimit,
            onToggleHome = ::toggleHome,
            onTogglePicture = ::togglePicture,
            onOpenFireTvSettings = { openOrWarn(Intent(Settings.ACTION_SETTINGS)) },
            onOpenAmazonHome = ::openAmazonHome,
        )
        Screen.PICKER -> AppPickerScreen(
            entries = installed,
            chosen = AppSelection.packages(installed, saved).toSet(),
            apps = apps,
            onToggle = ::toggleApp,
        )
        Screen.TIME_LIMIT -> TimeLimitScreen(
            store = limitStore,
            onSwitch = ::switchTimeLimit,
            onEditing = TimeLimitService::editing,
            remote = RemoteControl.of(this),
            onRemote = ::switchRemote,
            onExit = { screen = Screen.SETTINGS },
        )
        Screen.GAMES -> games?.let { found ->
            GamesScreen(
                games = found,
                selected = gameSystem,
                photo = photo,
                storageAllowed = storageAllowed,
                retroArchInstalled = retroArchInstalled,
                onAllowStorage = ::requestStorage,
                onSelect = { gameSystem = it },
                onOpen = {
                    gameSystem = it
                    screen = Screen.GAME_LIST
                },
            )
        }
        Screen.GAME_LIST -> gameSystem?.let { system ->
            GameListScreen(system, games?.get(system).orEmpty(), photo, onOpen = ::openGame)
        }
    }

    override fun onResume() {
        super.onResume()
        leavingOnPurpose = false
        HomeButtonService.launcherResumed(window)
        TimeLimitService.launcherShown(true)
        // Se alguém desligou o serviço por fora, ele volta aqui.
        TimeLimitService.sync(this)
        RemoteControl.of(this).update()
        retryGame()
        refreshHomeButton()
        saved = chosen.load()
        enhancedPicture = pictureChoice.enhanced
        storageAllowed = library.isAllowed
        lifecycleScope.launch {
            installed = withContext(Dispatchers.IO) {
                listOf(AppCatalog.GAMES) + AppCatalog.arrange(apps.list(), packageName)
            }
            photos = withContext(Dispatchers.IO) { library.list() }
        }
        refreshGames()
    }

    private fun refreshGames() {
        retroArchInstalled = gameLauncher.isRetroArchInstalled
        lifecycleScope.launch { games = withContext(Dispatchers.IO) { gameLibrary.list() } }
    }

    private fun openApp(app: AppEntry) {
        if (app == AppCatalog.GAMES) {
            // Os jogos podem ter chegado pelo computador com o launcher aberto.
            refreshGames()
            if (storageAllowed && !retroArchSetup.isAllowed) {
                leavingOnPurpose = true
                askToWrite.launch(WRITE_EXTERNAL_STORAGE)
            } else {
                applyRetroArchSetup()
            }
            screen = Screen.GAMES
        } else if (!apps.open(app)) {
            warn("Não foi possível abrir ${app.label}")
        }
    }

    private fun applyRetroArchSetup() {
        lifecycleScope.launch(Dispatchers.IO) { retroArchSetup.apply() }
    }

    private fun retryGame() {
        if (!gameLauncher.shouldRetry()) return
        lifecycleScope.launch {
            // Dá tempo de o processo antigo do RetroArch terminar.
            delay(RETRY_DELAY_MILLIS)
            if (gameLauncher.shouldRetry()) gameLauncher.retry()
        }
    }

    private fun openGame(game: Game) {
        if (!gameLauncher.launch(game, pictureChoice.enhanced)) warn("Instale o RetroArch na TV para abrir os jogos")
    }

    private fun requestStorage() {
        leavingOnPurpose = true
        askStorage.launch(READ_EXTERNAL_STORAGE)
    }

    /** Apps, jogos e telas do sistema abertos daqui passam todos por este método. */
    override fun startActivity(intent: Intent, options: Bundle?) {
        super.startActivity(intent, options)
        leavingOnPurpose = true
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!leavingOnPurpose) HomeButtonService.launcherLeft(window)
    }

    override fun onPause() {
        // Ao voltar de um app, os apps já estão à mão.
        resting = false
        wakingKey = null
        // Voltar aqui exige a senha de novo.
        if (screen == Screen.TIME_LIMIT) screen = Screen.SETTINGS
        HomeButtonService.launcherPaused()
        TimeLimitService.launcherShown(false)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        HomeButtonService.launcherFocusChanged(hasFocus)
    }

    /** O botão Home, com o launcher já aberto, volta dos ajustes para a tela inicial. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Se a tela já estava aberta, o Android não chama onResume.
        HomeButtonService.launcherResumed(window)
        gameLauncher.cancelRetry()
        lastKey = SystemClock.uptimeMillis()
        resting = intent.getBooleanExtra(EXTRA_RESTING, false)
        screen = Screen.HOME
    }

    private fun toggleApp(app: AppEntry) {
        val updated = AppSelection.toggle(installed.orEmpty(), saved, app.packageName)
        chosen.save(updated)
        saved = updated
    }

    private fun openTimeLimit() {
        if (limitSwitch.isAllowed) screen = Screen.TIME_LIMIT else warn("Falta a permissão mostrada em Botão Home, no fim desta tela")
    }

    private fun switchTimeLimit(on: Boolean) {
        limitStore.enabled = on
        TimeLimitService.sync(this)
        TimeLimitService.refresh()
    }

    private fun switchRemote(on: Boolean) {
        limitStore.remoteOn = on
        TimeLimitService.sync(this)
        RemoteControl.of(this).update()
    }

    private fun toggleHome() {
        homeSwitch.set(!homeSwitch.isOn)
        refreshHomeButton()
    }

    private fun togglePicture() {
        pictureChoice.enhanced = !pictureChoice.enhanced
        enhancedPicture = pictureChoice.enhanced
    }

    private fun refreshHomeButton() {
        homeAllowed = homeSwitch.isAllowed
        homeOn = homeSwitch.isOn
    }

    private fun openAmazonHome() {
        val intent = packageManager.getLeanbackLaunchIntentForPackage(HomeRedirect.AMAZON_LAUNCHER)
            ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        HomeButtonService.pause()
        openOrWarn(intent)
    }

    private fun openOrWarn(intent: Intent) {
        if (!apps.start(intent)) warn("Esta tela não está disponível no aparelho")
    }

    private fun warn(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    companion object {
        /** Abre mostrando a foto, como ao ligar a TV. */
        const val EXTRA_RESTING = "mostrar_foto"
    }
}
