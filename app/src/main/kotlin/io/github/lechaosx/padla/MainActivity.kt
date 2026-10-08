package io.github.lechaosx.padla

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import io.github.lechaosx.padla.ui.PadlaApp
import io.github.lechaosx.padla.ui.PadlaTheme
import io.github.lechaosx.padla.ui.destination

class MainActivity : ComponentActivity() {
    private var opened by mutableStateOf<NavKey?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A recreated activity restores its back stack, which already went where the intent led.
        if (savedInstanceState == null) opened = intent.destination()
        setContent { PadlaTheme { PadlaApp(opened) { opened = null } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        opened = intent.destination()
    }
}
