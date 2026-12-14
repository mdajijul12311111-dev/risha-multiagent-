package com.example.multiagent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.multiagent.master.RishaMasterApp
import com.example.ui.theme.MultiAgentTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      MultiAgentTheme(darkTheme = true) {
        RishaMasterApp()
      }
    }
  }
}
