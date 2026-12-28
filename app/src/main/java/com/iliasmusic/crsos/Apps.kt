package com.iliasmusic.crsos

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Rect
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class App(
    val key: String,
    val label: String,
    val pkg: String,
    val category: String,
    val icon: ImageBitmap?   // null: acceso CRS, se dibuja con sus iniciales
)

private val crsShortcuts = listOf(
    "store" to "CRS Store", "files" to "CRS Files", "music" to "CRS Music", "browser" to "CRS Browser",
    "weather" to "CRS Weather", "calendar" to "CRS Calendar", "settings" to "CRS Settings", "assistant" to "CRS Assistant"
)

fun loadApps(c: Context): List<App> {
    val pm = c.packageManager
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val real = pm.queryIntentActivities(query, 0)
        .filter { it.activityInfo.packageName != c.packageName }
        .map {
            val info = it.activityInfo
            App(
                "${info.packageName}/${info.name}", it.loadLabel(pm).toString(), info.packageName,
                categoryName(info.applicationInfo.category),
                it.loadIcon(pm).toBitmap(144, 144).asImageBitmap()
            )
        }
    val own = crsShortcuts.map { (id, name) -> App("crs:$id", name, c.packageName, "CRS OS", null) }
    return (real + own).sortedBy { it.label.lowercase() }
}

private fun categoryName(c: Int) = when (c) {
    ApplicationInfo.CATEGORY_GAME -> "Juegos"
    ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> "Multimedia"
    ApplicationInfo.CATEGORY_SOCIAL -> "Social"
    ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productividad"
    ApplicationInfo.CATEGORY_MAPS -> "Viajes"
    ApplicationInfo.CATEGORY_NEWS -> "Noticias"
    else -> "Otras"
}

fun Context.safeStart(i: Intent, options: android.os.Bundle? = null) {
    runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options) }
        .onFailure { Toast.makeText(this, "No hay ninguna app para esta acción", Toast.LENGTH_SHORT).show() }
}

private fun selector(category: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)

fun launch(c: Context, app: App, from: Rect? = null, adjacent: Boolean = false) {
    if (app.key.startsWith("crs:")) {
        val i = when (app.key.removePrefix("crs:")) {
            "store" -> selector(Intent.CATEGORY_APP_MARKET)
            "files" -> selector(Intent.CATEGORY_APP_FILES)
            "music" -> selector(Intent.CATEGORY_APP_MUSIC)
            "browser" -> selector(Intent.CATEGORY_APP_BROWSER)
            "calendar" -> selector(Intent.CATEGORY_APP_CALENDAR)
            "weather" -> Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com/"))
            "assistant" -> Intent(Intent.ACTION_VOICE_COMMAND)
            else -> Intent(c, SettingsActivity::class.java)
        }
        c.safeStart(i)
        return
    }
    val (pkg, cls) = app.key.split("/", limit = 2)
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(pkg, cls)
        .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    if (adjacent) intent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
    val anim = if (from != null && !Store.state.prefs.reduceMotion) {
        val view = (c as? android.app.Activity)?.window?.decorView
        view?.let { ActivityOptions.makeScaleUpAnimation(it, from.left, from.top, from.width(), from.height()).toBundle() }
    } else null
    c.safeStart(intent, anim)
}

fun appInfo(c: Context, pkg: String) =
    c.safeStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))

fun uninstall(c: Context, pkg: String) = c.safeStart(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))

/** Quita apps desinstaladas y añade las nuevas al final. */
fun sync(s: State, apps: List<App>): State {
    if (apps.size <= crsShortcuts.size) return s
    val keys = apps.map { it.key }.toSet()
    val folders = s.folders.map { f -> f.copy(apps = f.apps.filter { it in keys }) }.filter { it.apps.isNotEmpty() }
    val ids = folders.map { "folder:${it.id}" }.toSet()
    var items = s.items.filter { it in keys || it in ids }
    var dock = s.dock.filter { it in keys }
    val fresh = apps.map { it.key }.filter { it !in s.known }
    if (s.known.isEmpty()) {
        dock = listOf("crs:browser", "crs:music", "crs:files", "crs:settings").take(s.prefs.dockSize)
        items = fresh.filter { it !in dock }
    } else items = items + fresh
    return s.copy(items = items.distinct(), dock = dock, folders = folders,
        known = s.known + keys, hidden = s.hidden.filter { it in keys }.toSet())
}
