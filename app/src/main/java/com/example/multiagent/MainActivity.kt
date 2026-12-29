package com.example.multiagent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.multiagent.firebase.CloudSyncViewModel
import com.example.multiagent.firebase.FirebaseAuthGate
import com.example.multiagent.firebase.UserCloudRepository
import com.example.multiagent.master.RishaMasterApp
import com.example.multiagent.settings.AppPreferences
import com.example.ui.theme.MultiAgentTheme
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    val appPrefs = AppPreferences(applicationContext)
    setContent {
      var isDarkTheme by remember { mutableStateOf(appPrefs.isDarkTheme()) }
      MultiAgentTheme(darkTheme = isDarkTheme) {
        FirebaseAuthGate { user, onSignOut ->
          val cloudSyncViewModel: CloudSyncViewModel =
            viewModel(
              key = user.uid,
              factory =
                viewModelFactory {
                  initializer {
                    val app =
                      checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                      }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    CloudSyncViewModel(
                      repository = UserCloudRepository(db),
                      currentUserId = user.uid,
                    )
                  }
                },
            )
          RishaMasterApp(
            isDarkTheme = isDarkTheme,
            onToggleDarkTheme = { dark ->
              isDarkTheme = dark
              appPrefs.setDarkTheme(dark)
              cloudSyncViewModel.pushPreferencesSnapshot(appPrefs, dark)
            },
            cloudSyncViewModel = cloudSyncViewModel,
            currentUserEmail = user.email.orEmpty(),
            currentUserDisplayName = user.displayName.orEmpty(),
            onSignOut = onSignOut,
          )
        }
      }
    }
  }
}
