package com.iliasmusic.crsos

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import kotlin.concurrent.thread

class LauncherActivity : ComponentActivity() {
    private var apps by mutableStateOf<List<App>>(emptyList())
    private var homePresses by mutableIntStateOf(0)

    private val packages = object : LauncherApps.Callback() {
        override fun onPackageAdded(p: String, u: UserHandle) = reload()
        override fun onPackageRemoved(p: String, u: UserHandle) = reload()
        override fun onPackageChanged(p: String, u: UserHandle) = reload()
        override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = reload()
        override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = reload()
    }

    private fun reload() {
        thread {
            val list = loadApps(applicationContext)
            runOnUiThread { apps = list; Store.update { sync(it, list) } }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        getSystemService(LauncherApps::class.java).registerCallback(packages, Handler(Looper.getMainLooper()))
        setContent {
            val o = Store.state.prefs.orientation
            LaunchedEffect(o) {
                requestedOrientation = when (o) {
                    "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    "landscape" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
            CrsTheme { if (Store.state.prefs.onboarded) Home(apps, homePresses) else Onboarding() }
        }
    }

    override fun onResume() { super.onResume(); reload() }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); homePresses++ }

    override fun onDestroy() {
        getSystemService(LauncherApps::class.java).unregisterCallback(packages)
        super.onDestroy()
    }
}
