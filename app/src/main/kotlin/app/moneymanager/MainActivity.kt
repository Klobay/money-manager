package app.moneymanager

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import app.moneymanager.ui.App
import app.moneymanager.work.Shortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    val shortcut = MutableStateFlow<Shortcut?>(null)
    private val app get() = application as MoneyManagerApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (savedInstanceState == null) take(intent)
        lifecycleScope.launch { app.prefs.filterNotNull().map { it.lock }.distinctUntilChanged().collect(::hideFromRecents) }
        val coldStart = savedInstanceState == null && shortcut.value == null
        setContent { App(app = app, activity = this, coldStart = coldStart) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    private fun take(intent: Intent?) {
        Shortcut.from(intent)?.let { shortcut.value = it }
        Shortcut.clear(intent)
    }

    private fun hideFromRecents(locked: Boolean) {
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!locked)
        else if (locked) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStart() {
        super.onStart()
        app.lock.returned(app.prefs.value?.lockAfter ?: 0)
        app.refreshDay()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) app.lock.left()
    }
}
