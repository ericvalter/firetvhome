package io.github.ericvalter.firetvhome.apps

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import io.github.ericvalter.firetvhome.R
import io.github.ericvalter.firetvhome.domain.Accent
import io.github.ericvalter.firetvhome.domain.AppCatalog
import io.github.ericvalter.firetvhome.domain.AppEntry

/** Arte de um cartão. O banner ocupa o cartão inteiro; o ícone fica centralizado. */
data class AppArt(val image: ImageBitmap, val isBanner: Boolean, val accent: Int)

class InstalledApps(private val context: Context) {
    private val packages: PackageManager = context.packageManager
    private val artCache = LruCache<String, AppArt>(40)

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
        if (app == AppCatalog.GAMES) return gamesArt().also { artCache.put(app.packageName, it) }
        val component = ComponentName(app.packageName, app.activity)
        return try {
            val banner = banner(component)
            val bitmap = if (banner != null) {
                val scale = (BANNER_WIDTH.toFloat() / banner.intrinsicWidth.coerceAtLeast(1)).coerceAtMost(1f)
                val width = (banner.intrinsicWidth * scale).toInt().coerceAtLeast(1)
                val height = (banner.intrinsicHeight * scale).toInt().coerceAtLeast(1)
                banner.toBitmap(width, height)
            } else {
                packages.getActivityIcon(component).toBitmap(ICON_SIZE, ICON_SIZE)
            }
            AppArt(bitmap.asImageBitmap(), isBanner = banner != null, accent = accentOf(bitmap))
                .also { artCache.put(app.packageName, it) }
        } catch (_: PackageManager.NameNotFoundException) {
            null // Desinstalado entre a listagem e o desenho.
        }
    }

    private fun gamesArt(): AppArt {
        val bitmap = checkNotNull(context.getDrawable(R.drawable.games)).toBitmap(BANNER_WIDTH, BANNER_WIDTH * 9 / 16)
        return AppArt(bitmap.asImageBitmap(), isBanner = true, accent = accentOf(bitmap))
    }

    /** Busca a versão de maior resolução, porque o cartão central é grande. */
    private fun banner(component: ComponentName): Drawable? {
        val info = packages.getActivityInfo(component, 0)
        val id = if (info.banner != 0) info.banner else info.applicationInfo.banner
        if (id == 0) return null
        return try {
            packages.getResourcesForApplication(info.applicationInfo)
                .getDrawableForDensity(id, DisplayMetrics.DENSITY_XXXHIGH, null)
        } catch (_: Resources.NotFoundException) {
            null
        }?.takeIf { it.intrinsicWidth > 0 && it.intrinsicHeight > 0 }
            ?: packages.getActivityBanner(component)
            ?: packages.getApplicationBanner(component.packageName)
    }

    private fun accentOf(bitmap: Bitmap): Int {
        val small = bitmap.scale(24, 24).copy(Bitmap.Config.ARGB_8888, false)
        return Accent.of(IntArray(24 * 24).also { small.getPixels(it, 0, 24, 0, 0, 24, 24) })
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

    private companion object {
        const val BANNER_WIDTH = 720
        const val ICON_SIZE = 192
    }
}
