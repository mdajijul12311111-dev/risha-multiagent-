package com.example.multiagent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.multiagent.master.RishaMasterApp
import com.example.multiagent.settings.AppPreferences
import com.example.ui.theme.MultiAgentTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    val appPrefs = AppPreferences(applicationContext)
    setContent {
      var isDarkTheme by remember { mutableStateOf(appPrefs.isDarkTheme()) }
      MultiAgentTheme(darkTheme = isDarkTheme) {
        RishaMasterApp(
          isDarkTheme = isDarkTheme,
          onToggleDarkTheme = { dark ->
            isDarkTheme = dark
            appPrefs.setDarkTheme(dark)
          },
        )
      }
    }
  }
}
