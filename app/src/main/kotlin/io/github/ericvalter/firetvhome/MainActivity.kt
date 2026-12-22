package io.github.ericvalter.firetvhome

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import io.github.ericvalter.firetvhome.apps.ChosenApps
import io.github.ericvalter.firetvhome.apps.InstalledApps
import io.github.ericvalter.firetvhome.domain.AppCatalog
import io.github.ericvalter.firetvhome.domain.AppEntry
import io.github.ericvalter.firetvhome.domain.AppSelection
import io.github.ericvalter.firetvhome.domain.HomeRedirect
import io.github.ericvalter.firetvhome.home.HomeButtonService
import io.github.ericvalter.firetvhome.home.HomeButtonSwitch
import io.github.ericvalter.firetvhome.ui.AppPickerScreen
import io.github.ericvalter.firetvhome.ui.HomeScreen
import io.github.ericvalter.firetvhome.ui.LauncherTheme
import io.github.ericvalter.firetvhome.ui.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Screen { HOME, SETTINGS, PICKER }

class MainActivity : ComponentActivity() {
    private val apps by lazy { InstalledApps(this) }
    private val chosen by lazy { ChosenApps(this) }
    private val homeSwitch by lazy { HomeButtonSwitch(this) }

    private var installed by mutableStateOf<List<AppEntry>?>(null)
    private var saved by mutableStateOf<List<String>?>(null)
    private var selected by mutableStateOf<String?>(null)
    private var screen by mutableStateOf(Screen.HOME)
    private var homeOn by mutableStateOf(false)
    private var homeAllowed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LauncherTheme {
                // Como tela inicial, Voltar não tem para onde ir.
                BackHandler(enabled = screen != Screen.HOME || homeOn) {
                    screen = if (screen == Screen.PICKER) Screen.SETTINGS else Screen.HOME
                }
                installed?.let { Content(it) }
            }
        }
    }

    @Composable
    private fun Content(installed: List<AppEntry>) = when (screen) {
        Screen.HOME -> HomeScreen(
            entries = AppSelection.visible(installed, saved),
            selected = selected,
            apps = apps,
            onSelect = { selected = it.packageName },
            onOpen = { if (!apps.open(it)) warn("Não foi possível abrir ${it.label}") },
            onOpenSettings = { screen = Screen.SETTINGS },
        )
        Screen.SETTINGS -> SettingsScreen(
            version = "${BuildConfig.VERSION_NAME} (${BuildConfig.COMMIT})",
            packageName = packageName,
            homeAllowed = homeAllowed,
            homeOn = homeOn,
            onPickApps = { screen = Screen.PICKER },
            onToggleHome = ::toggleHome,
            onOpenFireTvSettings = { openOrWarn(Intent(Settings.ACTION_SETTINGS)) },
            onOpenAmazonHome = ::openAmazonHome,
        )
        Screen.PICKER -> AppPickerScreen(
            entries = installed,
            chosen = AppSelection.packages(installed, saved).toSet(),
            apps = apps,
            onToggle = ::toggleApp,
        )
    }

    override fun onResume() {
        super.onResume()
        refreshHomeButton()
        saved = chosen.load()
        lifecycleScope.launch {
            installed = withContext(Dispatchers.IO) { AppCatalog.arrange(apps.list(), packageName) }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        HomeButtonService.launcherFocusChanged(hasFocus)
    }

    /** O botão Home, com o launcher já aberto, volta dos ajustes para a tela inicial. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        screen = Screen.HOME
    }

    private fun toggleApp(app: AppEntry) {
        val updated = AppSelection.toggle(installed.orEmpty(), saved, app.packageName)
        chosen.save(updated)
        saved = updated
    }

    private fun toggleHome() {
        homeSwitch.set(!homeSwitch.isOn)
        refreshHomeButton()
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
}
