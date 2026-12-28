package com.example.multiagent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.step1.Step1Command
import com.example.multiagent.step1.Step1Controller
import com.example.multiagent.step1.Step1Intent
import com.example.multiagent.step2.AvatarState
import com.example.multiagent.step2.MoodState
import com.example.multiagent.step2.VoiceMoodConfig
import com.example.multiagent.step2.VoiceProfile
import com.example.multiagent.voice.LiveSessionPhase
import com.example.multiagent.voice.LiveTurnUiState

object RishaLiveAssistantLogic {
  fun mapLivePhaseToAvatarState(
    phase: LiveSessionPhase,
    isGuardStopped: Boolean,
  ): AvatarState {
    return when (phase) {
      LiveSessionPhase.STANDBY -> if (isGuardStopped) AvatarState.STOPPED else AvatarState.IDLE
      LiveSessionPhase.LIVE_LISTENING -> AvatarState.LISTENING
      LiveSessionPhase.LIVE_THINKING -> AvatarState.EXECUTING
      LiveSessionPhase.LIVE_SPEAKING -> AvatarState.SPEAKING
      LiveSessionPhase.LIVE_STOPPED -> AvatarState.STOPPED
    }
  }

  fun estimateSpeakDelayMs(replyText: String): Long {
    return (replyText.length * 65L).coerceIn(1_200L, 4_500L)
  }

  fun buildFallbackReply(spokenText: String, mood: MoodState): String {
    return when (mood) {
      MoodState.FOCUSED_URGENT -> "কমান্ডটি স্পষ্ট নয়; সংক্ষেপে বলুন কী করবেন।"
      MoodState.TIRED_STRESSED -> "শুনলাম: \"$spokenText\"। সহজ একটি কমান্ড বলুন, আমি সাহায্য করছি।"
      MoodState.ENERGETIC -> "শুনেছি: \"$spokenText\"! কী খুলতে বা করতে চান বলুন।"
      MoodState.FRIENDLY_CLEAR -> "শুনেছি: \"$spokenText\"। অ্যাপ খুলতে বা স্ক্রল করতে কমান্ড দিন।"
    }
  }

  fun buildShortAssistantReply(
    spokenText: String,
    parsed: Step1Command,
    mood: MoodState,
    step1Controller: Step1Controller,
  ): String {
    if (parsed.intent != Step1Intent.UNKNOWN) {
      return step1Controller.runCommand(parsed)
    }
    return buildFallbackReply(spokenText, mood)
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RishaLiveAssistantScreen(
  liveUi: LiveTurnUiState,
  avatarState: AvatarState,
  moodConfig: VoiceMoodConfig,
  outsideRunning: Boolean = false,
  hasMicPermission: Boolean,
  hasNotifPermission: Boolean = true,
  canDrawOverlay: Boolean = true,
  logs: List<String>,
  onToggleOutsideService: () -> Unit = {},
  onOpenOverlaySettings: () -> Unit = {},
  onOpenNotifSettings: () -> Unit = {},
  onToggleVoiceProfile: () -> Unit,
  onToggleMoodLock: () -> Unit,
  onListenClick: () -> Unit,
  onKillSwitchClick: () -> Unit,
  modifier: Modifier = Modifier,
  onSwitchToOrbView: (() -> Unit)? = null,
  isLiveCallActive: Boolean = false,
  isLiveCallPausedForPhone: Boolean = false,
  onToggleLiveCall: () -> Unit = {},
) {
  val isListening = liveUi.phase == LiveSessionPhase.LIVE_LISTENING
  var renderConfig by remember { mutableStateOf(HoloRenderConfig()) }
  var showFxSheet by remember { mutableStateOf(false) }

  Column(
    modifier = modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // টপ বার: Outside সার্ভিস টগল + ভয়েস প্রোফাইল ও মুড লক
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Elena & Ethan",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text =
              "${avatarState.label} • Outside: ${if (outsideRunning) "ON" else "OFF"} • ${if (moodConfig.voiceProfile == VoiceProfile.FEMALE) "Elena (Female)" else "Ethan (Male)"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(
          onClick = { showFxSheet = true },
          modifier = Modifier.testTag("live_fx_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = "হোলোগ্রাফিক FX সেটিংস",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onToggleOutsideService,
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (outsideRunning) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.surfaceVariant,
              contentColor =
                if (outsideRunning) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            ),
          modifier = Modifier.heightIn(min = 48.dp).testTag("live_outside_toggle_button"),
        ) {
          Text(if (outsideRunning) "Outside ON" else "Outside OFF")
        }
        OutlinedButton(
          onClick = onToggleVoiceProfile,
          modifier = Modifier.heightIn(min = 48.dp).testTag("live_voice_profile_button"),
        ) {
          Text(
            text =
              if (moodConfig.voiceProfile == VoiceProfile.FEMALE) "Elena (Female)"
              else "Ethan (Male)",
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
        OutlinedButton(
          onClick = onToggleMoodLock,
          modifier = Modifier.heightIn(min = 48.dp).testTag("live_mood_lock_button"),
        ) {
          Text(
            text = if (moodConfig.lockMood) "Locked" else "Auto",
            color =
              if (moodConfig.lockMood) MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = onToggleLiveCall,
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (isLiveCallActive) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.heightIn(min = 48.dp).testTag("live_call_toggle_button"),
        ) {
          Icon(
            imageVector = if (isLiveCallActive) Icons.Filled.CallEnd else Icons.Filled.HeadsetMic,
            contentDescription = null,
          )
          Spacer(Modifier.width(6.dp))
          Text(
            when {
              isLiveCallPausedForPhone -> "কল পজ"
              isLiveCallActive -> "কল বন্ধ"
              else -> "লাইভ কল"
            }
          )
        }
        if (onSwitchToOrbView != null) {
          OutlinedButton(
            onClick = onSwitchToOrbView,
            modifier = Modifier.heightIn(min = 48.dp).testTag("live_switch_to_orb_button"),
          ) {
            Text("অরব ভিউ", color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }

    // প্রয়োজন হলে শুধু অনুপস্থিত Notification / Overlay অনুমতির শর্টকাট
    if (!hasNotifPermission || !canDrawOverlay) {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text =
              buildString {
                  if (!hasNotifPermission) append("Notification অনুমতি বাকি। ")
                  if (!canDrawOverlay) {
                    append("Overlay অনুমতি না থাকায় Notification ট্রিগার সক্রিয় থাকবে।")
                  }
                }
                .trim(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
          )
          Spacer(Modifier.width(8.dp))
          if (!hasNotifPermission) {
            OutlinedButton(
              onClick = onOpenNotifSettings,
              modifier = Modifier.heightIn(min = 48.dp).testTag("live_open_notif_settings_button"),
            ) {
              Text("Notif", color = MaterialTheme.colorScheme.secondary)
            }
          } else if (!canDrawOverlay) {
            OutlinedButton(
              onClick = onOpenOverlaySettings,
              modifier =
                Modifier.heightIn(min = 48.dp).testTag("live_open_overlay_settings_button"),
            ) {
              Text("Overlay", color = MaterialTheme.colorScheme.secondary)
            }
          }
        }
      }
    }

    // 6-stage Holographic Orb preview (Instancing, PBR, Reflections, Bloom, Light Shafts, Color Grading)
    Box(
      modifier = Modifier.fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      val liveOrbColor =
        when (avatarState) {
          AvatarState.LISTENING -> MaterialTheme.colorScheme.tertiary
          AvatarState.SPEAKING -> MaterialTheme.colorScheme.secondary
          AvatarState.STOPPED -> MaterialTheme.colorScheme.error
          else -> MaterialTheme.colorScheme.primary
        }
      HolographicParticleOrb(
        avatarState = avatarState,
        orbColor = liveOrbColor,
        micRmsDb = liveUi.micRmsDb,
        renderConfig = renderConfig,
        modifier = Modifier.size(156.dp),
      )
    }

    // লাইভ অবস্থা ও ট্রান্সক্রিপ্ট কার্ড
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border =
        BorderStroke(
          1.dp,
          if (isListening) MaterialTheme.colorScheme.tertiary
          else MaterialTheme.colorScheme.outline,
        ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = liveUi.statusNoteBn,
          style = MaterialTheme.typography.labelLarge,
          color =
            if (liveUi.phase == LiveSessionPhase.LIVE_STOPPED) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.tertiary,
        )
        Text(
          text =
            liveUi.livePartial.ifBlank {
              liveUi.lastSpoken.ifBlank { "Standby · Listen বা বাইরে ট্রিগার চাপুন" }
            },
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (liveUi.lastReply.isNotBlank()) {
          Text(
            text = "রিপ্লাই: ${liveUi.lastReply}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // সাম্প্রতিক লগ
    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth().weight(1f),
    ) {
      if (logs.isEmpty()) {
        Column(
          modifier = Modifier.fillMaxSize().padding(20.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Filled.GraphicEq,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "এখনও কোনো লাইভ লগ নেই। Listen চেপে কথা শুরু করুন।",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(logs.reversed()) { line ->
            Text(
              text = "• $line",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    // Listen বাটন
    Button(
      onClick = onListenClick,
      colors =
        ButtonDefaults.buttonColors(
          containerColor =
            if (isListening) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth().height(58.dp).testTag("live_listen_button"),
    ) {
      Icon(Icons.Filled.Mic, contentDescription = "Listen")
      Spacer(Modifier.width(8.dp))
      Text(
        text =
          when {
            !hasMicPermission -> "Mic অনুমতি দিন"
            isListening -> "Listening..."
            else -> "Listen"
          },
        fontWeight = FontWeight.Bold,
      )
    }

    // Stop / Kill Switch বাটন
    Button(
      onClick = onKillSwitchClick,
      colors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth().height(54.dp).testTag("live_stop_kill_switch_button"),
    ) {
      Icon(Icons.Filled.Stop, contentDescription = "Stop or Kill Switch")
      Spacer(Modifier.width(8.dp))
      Text("Stop / Kill Switch", fontWeight = FontWeight.ExtraBold)
    }
  }

  if (showFxSheet) {
    ModalBottomSheet(
      onDismissRequest = { showFxSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      HoloRenderFxSheetContent(
        config = renderConfig,
        onUpdateConfig = { renderConfig = it },
      )
      Spacer(Modifier.height(16.dp))
    }
  }
}
