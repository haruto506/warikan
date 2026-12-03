package warikan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import warikan.app.ui.WarikanNavHost
import warikan.app.ui.WarikanTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as WarikanApplication).container
        setContent {
            WarikanTheme { WarikanNavHost(container) }
        }
    }
}
