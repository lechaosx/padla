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
    private var seen by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A recreated activity restores its back stack, which already went where the intent led.
        if (savedInstanceState == null) open(intent)
        setContent { PadlaTheme { PadlaApp(opened, seen, onOpened = { opened = null }, onSeen = { seen = null }) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    /** Goes where the [intent] leads, and notes the calls Padla could not screen that it shows the user as seen. */
    private fun open(intent: Intent) {
        opened = intent.destination()
        seen = if (intent.hasExtra(EXTRA_UNSCREENED)) intent.getLongExtra(EXTRA_UNSCREENED, 0) else null
    }
}
