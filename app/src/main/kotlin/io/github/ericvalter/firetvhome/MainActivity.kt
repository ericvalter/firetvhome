package io.github.ericvalter.firetvhome

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import io.github.ericvalter.firetvhome.apps.Favorites
import io.github.ericvalter.firetvhome.apps.InstalledApps
import io.github.ericvalter.firetvhome.domain.AppCatalog
import io.github.ericvalter.firetvhome.domain.AppEntry
import io.github.ericvalter.firetvhome.domain.HomeContent
import io.github.ericvalter.firetvhome.domain.HomeRedirect
import io.github.ericvalter.firetvhome.home.HomeButtonService
import io.github.ericvalter.firetvhome.home.HomeButtonSwitch
import io.github.ericvalter.firetvhome.ui.HomeScreen
import io.github.ericvalter.firetvhome.ui.LauncherTheme
import io.github.ericvalter.firetvhome.ui.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val apps by lazy { InstalledApps(this) }
    private val favorites by lazy { Favorites(this) }
    private val homeSwitch by lazy { HomeButtonSwitch(this) }

    private var entries = emptyList<AppEntry>()
    private var content by mutableStateOf<HomeContent?>(null)
    private var showSettings by mutableStateOf(false)
    private var homeOn by mutableStateOf(false)
    private var homeAllowed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LauncherTheme {
                // Como tela inicial, Voltar não tem para onde ir.
                BackHandler(enabled = showSettings || homeOn) { showSettings = false }
                if (showSettings) {
                    SettingsScreen(
                        version = "${BuildConfig.VERSION_NAME} (${BuildConfig.COMMIT})",
                        packageName = packageName,
                        homeAllowed = homeAllowed,
                        homeOn = homeOn,
                        onToggleHome = ::toggleHome,
                        onOpenFireTvSettings = { openOrWarn(Intent(Settings.ACTION_SETTINGS)) },
                        onOpenAmazonHome = ::openAmazonHome,
                    )
                } else {
                    content?.let {
                        HomeScreen(
                            content = it,
                            apps = apps,
                            onOpen = { app -> if (!apps.open(app)) warn("Não foi possível abrir ${app.label}") },
                            onToggleFavorite = ::toggleFavorite,
                            onOpenSettings = { showSettings = true },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHomeButton()
        lifecycleScope.launch {
            entries = withContext(Dispatchers.IO) { apps.list() }
            arrange()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        HomeButtonService.launcherFocusChanged(hasFocus)
    }

    /** O botão Home, com o launcher já aberto, volta dos ajustes para a tela inicial. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        showSettings = false
    }

    private fun arrange() {
        content = AppCatalog.arrange(entries, favorites.all(), packageName)
    }

    private fun toggleFavorite(app: AppEntry) {
        favorites.toggle(app.packageName)
        arrange()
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
