package com.kboard.shahid.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.kboard.shahid.app.data.preferences.AppSettings
import com.kboard.shahid.app.ui.navigation.KBoardNavHost
import com.kboard.shahid.app.ui.theme.KBoardTheme

class MainActivity : ComponentActivity() {

    private val deepLinkRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkRoute.value = intent?.getStringExtra("open_route")

        val container = (application as KBoardApplication).container
        setContent {
            val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
            KBoardTheme(themeSettings = settings.theme) {
                KBoardNavHost(
                    container = container,
                    settings = settings,
                    deepLinkRoute = deepLinkRoute.value,
                    onConsumeDeepLink = { deepLinkRoute.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLinkRoute.value = intent.getStringExtra("open_route")
    }
}
