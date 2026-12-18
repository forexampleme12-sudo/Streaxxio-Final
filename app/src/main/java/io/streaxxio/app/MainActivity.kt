package io.streaxxio.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import io.streaxxio.app.data.Prefs
import io.streaxxio.app.data.ThemeChoice
import io.streaxxio.app.ui.AppRoot
import io.streaxxio.app.ui.theme.StreaxxioTheme
import io.streaxxio.app.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* fine if denied */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Android 13+: runtime notification permission for the download service
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val themeFlow = Prefs.theme(this)
        setContent {
            val theme by themeFlow.collectAsState(initial = ThemeChoice.SYSTEM)
            val mode = when (theme) {
                ThemeChoice.SYSTEM -> ThemeMode.System
                ThemeChoice.LIGHT -> ThemeMode.Light
                ThemeChoice.DARK -> ThemeMode.Dark
            }
            StreaxxioTheme(mode = mode) {
                AppRoot()
            }
        }
    }
}
