package com.example.multiagent.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.multiagent.AGENT_NAME
import java.util.Locale

data class PersonaVoicePreset(
  val id: String,
  val label: String,
  val pitch: Float,
  val speechRate: Float,
  val preferredLocale: Locale,
)

object RishaVoicePresets {
  val list =
    listOf(
      PersonaVoicePreset(
        id = "calm",
        label = "Calm Strategist",
        pitch = 0.98f,
        speechRate = 0.96f,
        preferredLocale = Locale.forLanguageTag("bn-BD"),
      ),
      PersonaVoicePreset(
        id = "romantic",
        label = "Cute Romantic",
        pitch = 1.08f,
        speechRate = 0.95f,
        preferredLocale = Locale.forLanguageTag("bn-BD"),
      ),
      PersonaVoicePreset(
        id = "scout",
        label = "Energetic Scout",
        pitch = 1.05f,
        speechRate = 1.04f,
        preferredLocale = Locale.forLanguageTag("bn-BD"),
      ),
      PersonaVoicePreset(
        id = "villain",
        label = "Villain",
        pitch = 0.90f,
        speechRate = 0.92f,
        preferredLocale = Locale.US,
      ),
    )
}

class NaturalTtsController(context: Context) {
  private var isReady = false
  private var tts: TextToSpeech? = null

  init {
    tts =
      TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
          isReady = true
          applyPreset(RishaVoicePresets.list.first(), pitchOverride = null, rateOverride = null)
        }
      }
  }

  fun applyPreset(preset: PersonaVoicePreset, pitchOverride: Float?, rateOverride: Float?) {
    val engine = tts ?: return
    if (!isReady) return

    val chosenVoice: Voice? = selectBestVoice(engine, preset.preferredLocale)
    if (chosenVoice != null) {
      engine.voice = chosenVoice
    } else {
      val langResult = engine.setLanguage(preset.preferredLocale)
      if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
        engine.language = Locale.US
      }
    }

    val finalPitch = (pitchOverride ?: preset.pitch).coerceIn(0.80f, 1.25f)
    val finalRate = (rateOverride ?: preset.speechRate).coerceIn(0.75f, 1.30f)
    engine.setPitch(finalPitch)
    engine.setSpeechRate(finalRate)
  }

  private fun selectBestVoice(engine: TextToSpeech, locale: Locale): Voice? {
    val voices = runCatching { engine.voices }.getOrNull() ?: return null
    val matching =
      voices.filter { v ->
        !v.isNetworkConnectionRequired &&
          v.locale.language.equals(locale.language, ignoreCase = true)
      }
    return matching.firstOrNull { !it.name.contains("espeak", ignoreCase = true) }
      ?: matching.firstOrNull()
  }

  fun speak(text: String, flush: Boolean = true) {
    if (!isReady || text.isBlank()) return
    val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
    tts?.speak(text, mode, null, "risha_utt_${System.nanoTime()}")
  }

  fun shutdown() {
    runCatching {
      tts?.stop()
      tts?.shutdown()
    }
    tts = null
    isReady = false
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RishaProfileTopBar(
  title: String = AGENT_NAME,
  busyModeEnabled: Boolean,
  killSwitchEnabled: Boolean,
  onOpenProfile: () -> Unit,
) {
  TopAppBar(
    title = {
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text =
            when {
              killSwitchEnabled -> stringResource(R.string.topbar_status_kill_switch)
              busyModeEnabled -> stringResource(R.string.topbar_status_busy)
              else -> stringResource(R.string.topbar_status_ready)
            },
          style = MaterialTheme.typography.labelSmall,
          color =
            when {
              killSwitchEnabled -> MaterialTheme.colorScheme.error
              busyModeEnabled -> MaterialTheme.colorScheme.secondary
              else -> MaterialTheme.colorScheme.primary
            },
        )
      }
    },
    actions = {
      IconButton(
        onClick = onOpenProfile,
        modifier = Modifier.size(48.dp).testTag("open_profile_sheet_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.AccountCircle,
          contentDescription = stringResource(R.string.profile_controls_cd),
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(28.dp),
        )
      }
    },
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
      ),
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RishaProfileSheet(
  selectedPreset: PersonaVoicePreset,
  pitch: Float,
  speechRate: Float,
  killSwitchEnabled: Boolean,
  busyModeEnabled: Boolean,
  memories: List<String>,
  auditLogs: List<String>,
  onDismiss: () -> Unit,
  onSelectPreset: (PersonaVoicePreset) -> Unit,
  onPitchChange: (Float) -> Unit,
  onRateChange: (Float) -> Unit,
  onToggleKillSwitch: (Boolean) -> Unit,
  onToggleBusyMode: (Boolean) -> Unit,
  onDeleteMemory: (Int) -> Unit,
  onClearLogs: () -> Unit,
  onTestVoice: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.profile_sheet_title),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(48.dp).testTag("close_profile_sheet_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.profile_close_cd),
          )
        }
      }

      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.profile_kill_switch_label),
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = killSwitchEnabled,
              onCheckedChange = onToggleKillSwitch,
              modifier = Modifier.testTag("sheet_kill_switch"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.profile_busy_mode_label),
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = busyModeEnabled,
              onCheckedChange = onToggleBusyMode,
              modifier = Modifier.testTag("sheet_busy_mode_switch"),
            )
          }
        }
      }

      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.profile_voice_tuning_title),
            style = MaterialTheme.typography.titleMedium,
          )
          RishaVoicePresets.list.chunked(2).forEach { rowPresets ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              rowPresets.forEach { preset ->
                FilterChip(
                  selected = selectedPreset.id == preset.id,
                  onClick = { onSelectPreset(preset) },
                  label = { Text(preset.label, maxLines = 1) },
                  modifier =
                    Modifier.weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("sheet_preset_${preset.id}"),
                )
              }
            }
          }

          Text(
            text = "Speech Rate: ${String.format(Locale.US, "%.2f", speechRate)}",
            style = MaterialTheme.typography.bodyMedium,
          )
          Slider(
            value = speechRate,
            onValueChange = onRateChange,
            valueRange = 0.80f..1.20f,
            modifier = Modifier.testTag("sheet_rate_slider"),
          )

          Text(
            text = "Pitch: ${String.format(Locale.US, "%.2f", pitch)}",
            style = MaterialTheme.typography.bodyMedium,
          )
          Slider(
            value = pitch,
            onValueChange = onPitchChange,
            valueRange = 0.85f..1.15f,
            modifier = Modifier.testTag("sheet_pitch_slider"),
          )

          Button(
            onClick = onTestVoice,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sheet_test_voice_button"),
          ) {
            Icon(imageVector = Icons.Filled.VolumeUp, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(text = stringResource(R.string.profile_test_voice_button))
          }
        }
      }

      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Pinned Memory (${memories.size})",
            style = MaterialTheme.typography.titleMedium,
          )
          if (memories.isEmpty()) {
            Text(
              text = stringResource(R.string.profile_no_memories),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            memories.forEachIndexed { idx, item ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = item,
                  modifier = Modifier.weight(1f),
                  style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(
                  onClick = { onDeleteMemory(idx) },
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text(text = stringResource(R.string.profile_delete_memory))
                }
              }
            }
          }
        }
      }

      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.profile_audit_log_title),
              style = MaterialTheme.typography.titleMedium,
            )
            TextButton(
              onClick = onClearLogs,
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text(text = stringResource(R.string.audit_log_clear))
            }
          }
          if (auditLogs.isEmpty()) {
            Text(
              text = stringResource(R.string.profile_no_logs),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            auditLogs.takeLast(8).reversed().forEach { log ->
              Text(text = "• $log", style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}
