package com.hydropal.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.hydropal.app.ui.HydroPalApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HydroPalApp(onDarkChanged = { dark -> LaunchedEffect(dark) { matchSystemBars(dark) } })
        }
    }

    override fun onResume() {
        super.onResume()
        // Repairs reminders after Android stopped the app or cleared its alarm, and after notifications were allowed.
        container.scope.launch {
            container.refreshOutsideApp()
            if (container.hydration.settings.first().onboardingDone) container.updater.checkIfDue()
        }
    }

    private fun matchSystemBars(dark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
