package io.github.ericvalter.firetvhome.apps

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import io.github.ericvalter.firetvhome.domain.AppEntry

/** Arte de um cartão. O banner ocupa o cartão inteiro; o ícone fica centralizado. */
data class AppArt(val image: ImageBitmap, val isBanner: Boolean)

class InstalledApps(private val context: Context) {
    private val packages: PackageManager = context.packageManager
    private val artCache = LruCache<String, AppArt>(80)

    /** Consulta o sistema; chame fora da thread principal. */
    fun list(): List<AppEntry> =
        query(Intent.CATEGORY_LEANBACK_LAUNCHER, forTv = true) + query(Intent.CATEGORY_LAUNCHER, forTv = false)

    private fun query(category: String, forTv: Boolean): List<AppEntry> =
        packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0).map {
            AppEntry(
                packageName = it.activityInfo.packageName,
                activity = it.activityInfo.name,
                label = it.loadLabel(packages).toString(),
                forTv = forTv,
            )
        }

    fun cachedArt(app: AppEntry): AppArt? = artCache[app.packageName]

    /** Decodifica a imagem; chame fora da thread principal. */
    fun loadArt(app: AppEntry): AppArt? {
        val component = ComponentName(app.packageName, app.activity)
        return try {
            val banner = packages.getActivityBanner(component) ?: packages.getApplicationBanner(app.packageName)
            val art = if (banner != null) {
                AppArt(banner.toBitmap(320, 180).asImageBitmap(), isBanner = true)
            } else {
                AppArt(packages.getActivityIcon(component).toBitmap(96, 96).asImageBitmap(), isBanner = false)
            }
            art.also { artCache.put(app.packageName, it) }
        } catch (_: PackageManager.NameNotFoundException) {
            null // Desinstalado entre a listagem e o desenho.
        }
    }

    fun open(app: AppEntry): Boolean = start(
        Intent(Intent.ACTION_MAIN)
            .addCategory(if (app.forTv) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER)
            .setClassName(app.packageName, app.activity),
    )

    fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
