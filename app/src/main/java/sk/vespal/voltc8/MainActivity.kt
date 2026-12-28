package sk.vespal.voltc8

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import sk.vespal.voltc8.ui.AppRoot
import sk.vespal.voltc8.ui.VoltTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        MapLibre.getInstance(applicationContext)
        Lang.init(this)
        lifecycleScope.launch {
            App.load(applicationContext)
            if (App.me == null && Device.hasLocation(this@MainActivity)) Device.locate(applicationContext)
        }
        setContent { VoltTheme { AppRoot() } }
    }
}
