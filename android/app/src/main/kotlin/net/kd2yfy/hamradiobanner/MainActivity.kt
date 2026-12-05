package net.kd2yfy.hamradiobanner

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.prefs.collectAsStateWithLifecycle()
            MaterialTheme(colorScheme = darkColorScheme(primary = Amber, secondary = Blue, background = Bg, surface = Panel)) {
                Box(Modifier.fillMaxSize().background(Bg)) {
                    val p = prefs ?: return@Box   // still reading the saved settings
                    App(vm, p)
                }
            }
        }
    }

    @Composable
    private fun App(vm: MainViewModel, p: Prefs) {
        var showSettings by remember { mutableStateOf(p.firstRun) }
        // A shack display stays on, full screen, unless switched off in Settings.
        LaunchedEffect(p.keepScreenOn) {
            if (p.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        LaunchedEffect(showSettings) {
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (showSettings) bars.show(WindowInsetsCompat.Type.systemBars())
            else bars.hide(WindowInsetsCompat.Type.systemBars())
        }
        if (showSettings) {
            BackHandler { showSettings = false }
            SettingsScreen(p, onSave = { vm.save(it.copy(firstRun = false)); showSettings = false; vm.refreshAll() },
                onCancel = if (p.firstRun) null else ({ showSettings = false }),
                onTest = { draft -> vm.testStation(draft) },
                backgroundFile = vm.backgroundFile, installedVersion = vm.installedVersion,
                loadReleases = { net.kd2yfy.hamradiobanner.core.fetchReleases() },
                onInstall = { r -> vm.installUpdate(r) })
        } else {
            ShackDisplay(vm, p, onSettings = { showSettings = true })
        }
    }
}
