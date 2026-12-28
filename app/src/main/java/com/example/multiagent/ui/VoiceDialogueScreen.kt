package com.example.multiagent.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.multiagent.voice.DialogueSpeaker
import com.example.multiagent.voice.RealisticVoiceEngine
import com.example.multiagent.voice.VoicePersona

@Composable
fun VoiceDialogueScreen(
  linesToSpeak: List<String>,
  modifier: Modifier = Modifier,
  proxyEndpointUrl: String = "",
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var persona by remember { mutableStateOf(VoicePersona.ELENA) }
  var isSpeaking by remember { mutableStateOf(false) }
  var activeText by remember { mutableStateOf("") }

  val engine =
    remember(proxyEndpointUrl) {
      RealisticVoiceEngine(context, proxyEndpointUrl) { speaking, text ->
        isSpeaking = speaking
        activeText = text
      }
    }
  val speaker = remember(engine) { DialogueSpeaker(scope, engine) }

  DisposableEffect(engine) {
    onDispose { engine.release() }
  }

  Column(
    modifier = modifier.fillMaxWidth().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      VoicePersona.entries.forEach { item ->
        FilterChip(
          selected = persona == item,
          onClick = { persona = item },
          label = { Text(item.labelBn) },
          modifier =
            Modifier.heightIn(min = 48.dp)
              .testTag("voice_persona_chip_${item.name.lowercase()}"),
        )
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(
        onClick = { speaker.sayAll(linesToSpeak, persona) },
        modifier = Modifier.heightIn(min = 48.dp).testTag("voice_say_all_button"),
      ) {
        Text("সব কথা বলুন")
      }
      OutlinedButton(
        onClick = { speaker.kill() },
        modifier = Modifier.heightIn(min = 48.dp).testTag("voice_kill_switch_button"),
      ) {
        Text("Kill Switch")
      }
    }
    if (isSpeaking && activeText.isNotBlank()) {
      Text(
        text = activeText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
