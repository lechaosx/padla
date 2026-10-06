package io.github.lechaosx.padla

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.lechaosx.padla.ui.PadlaApp
import io.github.lechaosx.padla.ui.PadlaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PadlaTheme { PadlaApp() } }
    }
}
