package com.iliasmusic.crsos

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.delay
import java.util.Calendar

fun color(hex: String, fallback: Color = Color(0xFF3A7BFF)) =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

@Composable
fun isDark(p: Prefs): Boolean {
    val system = isSystemInDarkTheme()
    var hour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) } }
    return when (p.mode) {
        "light" -> false
        "dark" -> true
        "schedule" -> if (p.darkFrom > p.darkTo) hour >= p.darkFrom || hour < p.darkTo
                      else hour >= p.darkFrom && hour < p.darkTo
        else -> system
    }
}

@Composable
fun CrsTheme(content: @Composable () -> Unit) {
    val p = Store.state.prefs
    val dark = isDark(p)
    val accent = color(p.accent)
    val bg by animateColorAsState(
        if (dark) Color(0xFF101014) else Color(0xFFF2F2F7),
        tween(if (p.reduceMotion) 0 else 500), label = "bg")
    val surface = if (dark) (if (p.highContrast) Color.Black else Color(0xFF1C1C1E)) else Color.White
    val on = if (dark) Color.White else Color.Black
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = accent, onPrimary = Color.White, background = bg, onBackground = on,
        surface = surface, onSurface = on, surfaceVariant = surface, onSurfaceVariant = on,
        surfaceContainer = surface, surfaceContainerHigh = surface, surfaceContainerLow = surface)
    val family = when (p.font) { "serif" -> FontFamily.Serif; "mono" -> FontFamily.Monospace; else -> FontFamily.Default }
    val t = Typography()
    val type = t.copy(
        bodyLarge = t.bodyLarge.copy(fontFamily = family), bodyMedium = t.bodyMedium.copy(fontFamily = family),
        bodySmall = t.bodySmall.copy(fontFamily = family), titleLarge = t.titleLarge.copy(fontFamily = family),
        titleMedium = t.titleMedium.copy(fontFamily = family), labelLarge = t.labelLarge.copy(fontFamily = family),
        labelSmall = t.labelSmall.copy(fontFamily = family), headlineMedium = t.headlineMedium.copy(fontFamily = family),
        displayMedium = t.displayMedium.copy(fontFamily = family))
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * p.textScale)) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}

/** Fondo dinámico (degradado en movimiento) o imagen elegida por el usuario. */
@Composable
fun Wallpaper() {
    val p = Store.state.prefs
    val dark = isDark(p)
    val context = LocalContext.current
    val image = remember(p.wallImage) {
        if (p.wallImage.isEmpty()) null else runCatching {
            val uri = Uri.parse(p.wallImage)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2560) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
        }.getOrNull()
    }
    if (image != null) {
        Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (dark || p.highContrast) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (p.highContrast) .55f else .3f)))
        return
    }
    val colors = (if (dark) p.wallDark else p.wallLight).map { color(it) }
    val shift = if (p.reduceMotion || p.highContrast) 0f else {
        val tr = rememberInfiniteTransition(label = "wall")
        val v by tr.animateFloat(0f, 900f, infiniteRepeatable(tween(18_000), RepeatMode.Reverse), label = "shift")
        v
    }
    Box(Modifier.fillMaxSize().background(
        if (p.highContrast) Brush.linearGradient(listOf(if (dark) Color.Black else Color.White, if (dark) Color.Black else Color.White))
        else Brush.linearGradient(colors, Offset(shift, 0f), Offset(1100f - shift, 2200f))))
}
