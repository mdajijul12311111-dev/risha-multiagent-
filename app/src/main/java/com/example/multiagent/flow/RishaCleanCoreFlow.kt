package com.example.multiagent.flow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.character.CharacterIdentity
import com.example.multiagent.character.RenderTier
import com.example.multiagent.character.RihadOrRishaStage
import com.example.multiagent.character.VoiceGender

enum class RishaStage {
  CALIBRATING,
  READY_MAIN,
}

data class RishaCoreState(
  val assistantName: String = "রিশা",
  val userCallName: String = "আপনি",
  val stage: RishaStage = RishaStage.CALIBRATING,
  val gender: VoiceGender = VoiceGender.FEMALE,
  val activity: CharacterActivity = CharacterActivity.IDLE,
  val tier: RenderTier = RenderTier.HIGH_2K,
  val statusText: String = "রিশা প্রস্তুত হচ্ছে...",
)

@Composable
fun RishaCleanCoreScreen(
  state: RishaCoreState,
  onFinishCalibration: () -> Unit,
  onRunCommand: (String) -> Unit,
  onToggleGender: (VoiceGender) -> Unit,
  onChangeActivity: (CharacterActivity) -> Unit,
  onChangeTier: (RenderTier) -> Unit,
  onOpenProfile: () -> Unit,
  onMicClick: (() -> Unit)? = null,
  onOpenSetupWizard: (() -> Unit)? = null,
  onOpenMaster: (() -> Unit)? = null,
  onOpenJarvis: (() -> Unit)? = null,
  onOpenConsole: (() -> Unit)? = null,
  isListening: Boolean = false,
  modifier: Modifier = Modifier,
) {
  var commandInput by remember { mutableStateOf("") }
  val activeIdentity = remember(state.gender) { CharacterIdentity.fromGender(state.gender) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 640.dp)
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${activeIdentity.banglaName} • বাংলা এআই এজেন্ট",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "সম্বোধন: ${state.userCallName}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        TextButton(
          onClick = onOpenProfile,
          modifier = Modifier.heightIn(min = 48.dp).testTag("core_open_profile_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.core_profile_button))
        }
      }

      RihadOrRishaStage(
        gender = state.gender,
        activity = state.activity,
        tier = state.tier,
        isSpeaking = state.activity == CharacterActivity.TALKING,
      )

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("core_status_banner"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = state.statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      if (state.stage == RishaStage.CALIBRATING) {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("core_calibration_card"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.core_calibration_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(R.string.core_calibration_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              VoiceGender.entries.forEach { g ->
                FilterChip(
                  selected = state.gender == g,
                  onClick = { onToggleGender(g) },
                  label = { Text(g.label, maxLines = 1) },
                  modifier =
                    Modifier.heightIn(min = 48.dp)
                      .testTag("core_cal_gender_${g.name.lowercase()}"),
                )
              }
              RenderTier.entries.forEach { t ->
                FilterChip(
                  selected = state.tier == t,
                  onClick = { onChangeTier(t) },
                  label = { Text(t.label, maxLines = 1) },
                  modifier =
                    Modifier.heightIn(min = 48.dp)
                      .testTag("core_cal_tier_${t.name.lowercase()}"),
                )
              }
            }
            Button(
              onClick = onFinishCalibration,
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 52.dp)
                  .testTag("core_finish_calibration_button"),
              shape = MaterialTheme.shapes.small,
            ) {
              Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = stringResource(R.string.core_finish_calibration_button))
            }
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          VoiceGender.entries.forEach { g ->
            FilterChip(
              selected = state.gender == g,
              onClick = { onToggleGender(g) },
              label = { Text(g.label, maxLines = 1) },
              modifier =
                Modifier.heightIn(min = 48.dp).testTag("core_gender_${g.name.lowercase()}"),
            )
          }
          RenderTier.entries.forEach { t ->
            FilterChip(
              selected = state.tier == t,
              onClick = { onChangeTier(t) },
              label = { Text(t.label, maxLines = 1) },
              modifier =
                Modifier.heightIn(min = 48.dp).testTag("core_tier_${t.name.lowercase()}"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(
            CharacterActivity.IDLE,
            CharacterActivity.WALKING,
            CharacterActivity.PLAYING,
            CharacterActivity.EATING,
            CharacterActivity.FUN,
          ).forEach { act ->
            AssistChip(
              onClick = { onChangeActivity(act) },
              label = { Text(act.label, maxLines = 1) },
              modifier =
                Modifier.heightIn(min = 48.dp).testTag("core_activity_${act.name.lowercase()}"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = commandInput,
            onValueChange = { commandInput = it },
            label = { Text(text = stringResource(R.string.core_command_hint)) },
            modifier = Modifier.weight(1f).testTag("core_command_input"),
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions =
              KeyboardActions(
                onSend = {
                  if (commandInput.isNotBlank()) {
                    onRunCommand(commandInput.trim())
                    commandInput = ""
                  }
                }
              ),
          )

          if (onMicClick != null) {
            FilledIconButton(
              onClick = onMicClick,
              modifier = Modifier.size(52.dp).testTag("core_mic_button"),
              colors =
                IconButtonDefaults.filledIconButtonColors(
                  containerColor =
                    if (isListening) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.secondaryContainer,
                  contentColor =
                    if (isListening) MaterialTheme.colorScheme.onError
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
              Icon(
                imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                contentDescription =
                  if (isListening) stringResource(R.string.voice_input_stop)
                  else stringResource(R.string.voice_input_start),
              )
            }
          }
        }

        Button(
          onClick = {
            if (commandInput.isNotBlank()) {
              onRunCommand(commandInput.trim())
              commandInput = ""
            }
          },
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 52.dp)
              .testTag("core_send_command_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.core_send_command_button))
        }
      }

      if (onOpenSetupWizard != null) {
        FilledTonalButton(
          onClick = onOpenSetupWizard,
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("core_open_setup_gate_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.setup_wizard_open_button))
        }
      }

      if (onOpenMaster != null) {
        FilledTonalButton(
          onClick = onOpenMaster,
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("core_open_master_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.core_open_master_button))
        }
      }

      if (onOpenJarvis != null) {
        FilledTonalButton(
          onClick = onOpenJarvis,
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("core_open_jarvis_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.core_open_jarvis_button))
        }
      }

      if (onOpenConsole != null) {
        FilledTonalButton(
          onClick = onOpenConsole,
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("core_open_full_console_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.core_open_console_button))
        }
      }
    }
  }
}
