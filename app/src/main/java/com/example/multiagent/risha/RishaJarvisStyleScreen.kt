package com.example.multiagent.risha

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.character.RenderTier
import com.example.multiagent.character.RihadOrRishaStage
import com.example.multiagent.character.VoiceGender
import com.example.multiagent.mode.AppExecutionContext
import com.example.multiagent.mode.MultiLangAvroParser
import com.example.multiagent.mode.RishaUnifiedCommandProcessor
import com.example.multiagent.rules.AdultContentGuard
import com.example.multiagent.rules.RishaWakeMatcher
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource

enum class RishaListenState(val banglaLabel: String) {
  IDLE("অপেক্ষমাণ"),
  LISTENING("শুনছি..."),
  SPEAKING("কথা বলছি..."),
}

data class RishaLogEntry(
  val sender: String,
  val message: String,
  val tag: String = "INFO",
)

data class RishaUiState(
  val isInitialized: Boolean = false,
  val apiKey: String = "",
  val voiceState: RishaListenState = RishaListenState.IDLE,
  val gender: VoiceGender = VoiceGender.FEMALE,
  val activity: CharacterActivity = CharacterActivity.IDLE,
  val tier: RenderTier = RenderTier.HIGH_2K,
  val busyMode: Boolean = false,
  val ownerVoiceVerified: Boolean = true,
  val logs: List<RishaLogEntry> =
    listOf(RishaLogEntry("রিশা", "সিস্টেম প্রস্তুত। 'রিশা' বলে ডাকুন।", "READY")),
  val pendingConfirmation: AgentActionRequest? = null,
)

internal data class JarvisCommandResolution(
  val updatedState: RishaUiState,
  val approvedActionToExecute: AgentActionRequest? = null,
  val fallbackPromptToAskAi: String? = null,
  val spokenReply: String? = null,
)

internal fun processRishaJarvisCommand(
  currentState: RishaUiState,
  rawInput: String,
  actionGuard: ActionGuard,
): JarvisCommandResolution {
  val trimmed = rawInput.trim()
  if (trimmed.isEmpty()) {
    return JarvisCommandResolution(currentState)
  }

  fun appendLog(state: RishaUiState, sender: String, message: String, tag: String): RishaUiState {
    return state.copy(logs = (state.logs + RishaLogEntry(sender, message, tag)).takeLast(40))
  }

  var next = appendLog(currentState, "আপনি", trimmed, "USER_DIRECT")

  if (actionGuard.isKillSwitchEnabled) {
    val msg = "কিল-সুইচ চালু থাকায় কোনো অ্যাকশন চলবে না।"
    next = appendLog(next, "রিশা", msg, "BLOCKED")
    return JarvisCommandResolution(next, spokenReply = msg)
  }

  if (!next.ownerVoiceVerified) {
    val msg = "ভয়েস যাচাই হয়নি। অনুমোদিত ভয়েস ছাড়া কমান্ড ব্লক করা হয়েছে।"
    next = appendLog(next, "রিশা", msg, "VOICE_LOCK")
    return JarvisCommandResolution(next, spokenReply = msg)
  }

  if (AdultContentGuard.containsAdultOr18Plus(trimmed)) {
    val msg = AdultContentGuard.safeRefusalMessage()
    next = appendLog(next, "রিশা", msg, "SAFE_FILTER")
    return JarvisCommandResolution(next, spokenReply = msg)
  }

  if (!RishaWakeMatcher.isCallingRisha(trimmed)) {
    val msg = "আমাকে 'রিশা' নামে ডাকুন, তারপর নির্দেশ দিন।"
    next = appendLog(next, "রিশা", msg, "WAKE_MISS")
    return JarvisCommandResolution(next)
  }

  val unified =
    RishaUnifiedCommandProcessor(actionGuard).process(
      rawInput = trimmed,
      source = InputSource.USER_DIRECT,
      executionContext = AppExecutionContext.INSIDE_APP,
      ownerVoiceVerified = next.ownerVoiceVerified,
    )
  if (!unified.isAllowedToProceed) {
    if (unified.responseText.isNotBlank()) {
      next = appendLog(next, "রিশা", unified.responseText, "GATE")
    }
    return JarvisCommandResolution(next, spokenReply = unified.responseText.ifBlank { null })
  }

  val stripped = RishaWakeMatcher.stripWakeName(trimmed)
  val cleanCmd = unified.normalizedCommand
  next = next.copy(voiceState = RishaListenState.SPEAKING, activity = CharacterActivity.TALKING)

  var approvedAction: AgentActionRequest? = null
  var fallbackPrompt: String? = null
  var spokenReply: String? = null

  when {
    cleanCmd.isBlank() -> {
      spokenReply = unified.responseText
      next = appendLog(next, "রিশা", spokenReply, "WAKE_OK")
    }
    cleanCmd.contains("youtube") || cleanCmd.contains("গান") -> {
      val req =
        AgentActionRequest(
          type = AgentActionType.OPEN_APP,
          source = InputSource.USER_DIRECT,
          target = "com.google.android.youtube",
          summary = "অনুমোদিত অ্যাপ YouTube খোলা হচ্ছে",
          requiresConfirmation = false,
        )
      when (val decision = actionGuard.evaluate(req)) {
        is GuardDecision.Allow -> {
          spokenReply = "YouTube খোলার অ্যাকশন অনুমোদিত হয়েছে।"
          next = appendLog(next, "রিশা", spokenReply, "ALLOW")
          approvedAction = req
        }
        is GuardDecision.RequireConfirmation -> {
          next = next.copy(pendingConfirmation = decision.request)
          spokenReply = "YouTube খোলার আগে অনুমোদন দিন।"
        }
        is GuardDecision.Block -> {
          spokenReply = "ব্লক: ${decision.reason}"
          next = appendLog(next, "রিশা", spokenReply, "BLOCK")
        }
      }
    }
    cleanCmd.contains("ব্যস্ত") || cleanCmd.contains("busy") -> {
      spokenReply =
        "ব্যস্ত মোড চালু করা হয়েছে। জরুরি কল/মেসেজ এলে সাথে সাথে জানাবো এবং বাকিগুলোর সারাংশ জমা রাখবো।"
      next = appendLog(next.copy(busyMode = true), "রিশা", spokenReply, "BUSY_MODE")
    }
    cleanCmd.contains("ঘুর") || cleanCmd.contains("হাঁট") || cleanCmd == "walk" -> {
      spokenReply = "আমি এখন ঘুরে বেড়াচ্ছি।"
      next = appendLog(next.copy(activity = CharacterActivity.WALKING), "রিশা", spokenReply, "MOTION")
    }
    cleanCmd.contains("খেল") || cleanCmd == "play" -> {
      spokenReply = "চলো, একটু খেলি!"
      next = appendLog(next.copy(activity = CharacterActivity.PLAYING), "রিশা", spokenReply, "MOTION")
    }
    cleanCmd.contains("খা") || cleanCmd == "eat" -> {
      spokenReply = "আমি এখন খাচ্ছি।"
      next = appendLog(next.copy(activity = CharacterActivity.EATING), "রিশা", spokenReply, "MOTION")
    }
    cleanCmd.contains("মজা") || cleanCmd == "fun" -> {
      spokenReply = "দারুণ মজা হচ্ছে!"
      next = appendLog(next.copy(activity = CharacterActivity.FUN), "রিশা", spokenReply, "MOTION")
    }
    else -> {
      val langTag = unified.language.label
      spokenReply = "বুঝেছি ($langTag): '$stripped'।"
      next = appendLog(next, "রিশা", "বুঝেছি ($langTag): '$trimmed' — প্রসেস করা হচ্ছে।", "REPLY")
      fallbackPrompt = stripped
    }
  }

  return JarvisCommandResolution(
    updatedState = next.copy(voiceState = RishaListenState.IDLE),
    approvedActionToExecute = approvedAction,
    fallbackPromptToAskAi = fallbackPrompt,
    spokenReply = spokenReply,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RishaJarvisStyleScreen(
  actionGuard: ActionGuard,
  onOpenProfile: () -> Unit,
  onExecuteApprovedAction: (AgentActionRequest) -> Unit,
  initialState: RishaUiState = RishaUiState(),
  onSpeakReply: ((String) -> Unit)? = null,
  onFallbackAiPrompt: ((String) -> Unit)? = null,
  onSyncGender: ((VoiceGender) -> Unit)? = null,
  onSyncTier: ((RenderTier) -> Unit)? = null,
  onSyncActivity: ((CharacterActivity) -> Unit)? = null,
  onBackToCore: (() -> Unit)? = null,
  onMicTrigger: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var state by remember(initialState.isInitialized) { mutableStateOf(initialState) }
  var commandText by remember { mutableStateOf("") }

  fun appendLog(sender: String, message: String, tag: String = "INFO") {
    state = state.copy(logs = (state.logs + RishaLogEntry(sender, message, tag)).takeLast(40))
  }

  fun handleCommand(rawInput: String) {
    val resolution = processRishaJarvisCommand(state, rawInput, actionGuard)
    state = resolution.updatedState
    if (resolution.updatedState.activity != initialState.activity) {
      onSyncActivity?.invoke(resolution.updatedState.activity)
    }
    resolution.approvedActionToExecute?.let(onExecuteApprovedAction)
    resolution.fallbackPromptToAskAi?.let { prompt -> onFallbackAiPrompt?.invoke(prompt) }
    resolution.spokenReply?.let { reply -> onSpeakReply?.invoke(reply) }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = if (onBackToCore != null) WindowInsets(0) else WindowInsets(0),
    topBar = {
      TopAppBar(
        navigationIcon = {
          if (onBackToCore != null) {
            IconButton(
              onClick = onBackToCore,
              modifier = Modifier.size(48.dp).testTag("jarvis_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.core_back_to_clean_mode),
              )
            }
          }
        },
        title = {
          Column {
            Text(
              text = stringResource(R.string.jarvis_topbar_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text =
                when {
                  actionGuard.isKillSwitchEnabled -> stringResource(R.string.jarvis_status_kill_switch)
                  state.busyMode -> stringResource(R.string.jarvis_status_busy)
                  else -> stringResource(R.string.jarvis_status_active)
                },
              style = MaterialTheme.typography.labelSmall,
              color =
                if (actionGuard.isKillSwitchEnabled) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
          }
        },
        actions = {
          IconButton(
            onClick = onOpenProfile,
            modifier = Modifier.size(48.dp).testTag("jarvis_profile_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.AccountCircle,
              contentDescription = stringResource(R.string.profile_controls_cd),
            )
          }
        },
      )
    },
  ) { innerPadding ->
    if (!state.isInitialized) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = stringResource(R.string.jarvis_init_title),
          style = MaterialTheme.typography.headlineSmall,
        )
        Text(
          text = stringResource(R.string.jarvis_init_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = state.apiKey,
          onValueChange = { state = state.copy(apiKey = it) },
          label = { Text(text = stringResource(R.string.byok_input_hint)) },
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth().testTag("jarvis_init_key_input"),
          singleLine = true,
        )
        Button(
          onClick = {
            state = state.copy(isInitialized = true, voiceState = RishaListenState.LISTENING)
            appendLog("রিশা", "রিশা সিস্টেম চালু হয়েছে।", "INIT")
          },
          modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("jarvis_init_start_button"),
        ) {
          Text(text = stringResource(R.string.jarvis_init_start_button))
        }
        FilledTonalButton(
          onClick = {
            state = state.copy(isInitialized = true, voiceState = RishaListenState.IDLE)
            appendLog("রিশা", "Firebase AI সহ রিশা সিস্টেম চালু হয়েছে।", "INIT")
          },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("jarvis_init_firebase_button"),
        ) {
          Text(text = stringResource(R.string.byok_continue_firebase_ai))
        }
      }
    } else {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        RihadOrRishaStage(
          gender = state.gender,
          activity = state.activity,
          tier = state.tier,
          isSpeaking =
            state.voiceState == RishaListenState.SPEAKING ||
              state.activity == CharacterActivity.TALKING,
          modifier = Modifier.height(215.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "স্ট্যাটাস: ${state.voiceState.banglaLabel}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            VoiceGender.entries.forEach { g ->
              FilterChip(
                selected = state.gender == g,
                onClick = {
                  state = state.copy(gender = g)
                  onSyncGender?.invoke(g)
                },
                label = { Text(g.label, maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("jarvis_gender_${g.name.lowercase()}"),
              )
            }
            RenderTier.entries.forEach { t ->
              FilterChip(
                selected = state.tier == t,
                onClick = {
                  state = state.copy(tier = t)
                  onSyncTier?.invoke(t)
                },
                label = { Text(t.label, maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("jarvis_tier_${t.name.lowercase()}"),
              )
            }
          }
        }

        Surface(
          modifier = Modifier.fillMaxWidth().weight(1f).testTag("jarvis_log_panel"),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          LazyColumn(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(state.logs) { entry ->
              val tagColor =
                when (entry.tag) {
                  "BLOCKED", "BLOCK", "VOICE_LOCK", "SAFE_FILTER" -> MaterialTheme.colorScheme.error
                  "ALLOW", "APPROVED", "READY", "INIT" -> MaterialTheme.colorScheme.tertiary
                  else -> MaterialTheme.colorScheme.primary
                }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "[${entry.tag}]",
                  color = tagColor,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "${entry.sender}: ${entry.message}",
                  color = MaterialTheme.colorScheme.onSurface,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledIconButton(
            onClick = {
              state =
                state.copy(
                  voiceState =
                    if (state.voiceState == RishaListenState.LISTENING) {
                      RishaListenState.IDLE
                    } else {
                      RishaListenState.LISTENING
                    }
                )
              onMicTrigger?.invoke()
            },
            modifier = Modifier.size(48.dp).testTag("jarvis_mic_button"),
            colors =
              IconButtonDefaults.filledIconButtonColors(
                containerColor =
                  if (state.voiceState == RishaListenState.LISTENING) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.secondaryContainer
              ),
          ) {
            Icon(
              imageVector =
                if (state.voiceState == RishaListenState.LISTENING) Icons.Filled.MicOff
                else Icons.Filled.Mic,
              contentDescription = stringResource(R.string.jarvis_mic_cd),
            )
          }
          OutlinedTextField(
            value = commandText,
            onValueChange = { commandText = it },
            modifier = Modifier.weight(1f).testTag("jarvis_command_input"),
            placeholder = { Text(text = stringResource(R.string.jarvis_command_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions =
              KeyboardActions(
                onSend = {
                  if (commandText.isNotBlank()) {
                    val textToSend = commandText
                    commandText = ""
                    handleCommand(textToSend)
                  }
                }
              ),
          )
          FilledIconButton(
            onClick = {
              if (commandText.isNotBlank()) {
                val textToSend = commandText
                commandText = ""
                handleCommand(textToSend)
              }
            },
            modifier = Modifier.size(48.dp).testTag("jarvis_send_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = stringResource(R.string.jarvis_send_cd),
            )
          }
        }
      }
    }

    val pending = state.pendingConfirmation
    if (pending != null) {
      AlertDialog(
        onDismissRequest = {
          state = state.copy(pendingConfirmation = null)
          appendLog("রিশা", "অ্যাকশন বাতিল করা হয়েছে।", "CANCELLED")
        },
        title = { Text(text = stringResource(R.string.security_confirm_title)) },
        text = { Text("${pending.summary}\nটার্গেট: ${pending.target}") },
        confirmButton = {
          Button(
            onClick = {
              val approved = actionGuard.approveAndRecord(pending)
              state = state.copy(pendingConfirmation = null)
              if (approved is GuardDecision.Allow) {
                appendLog("রিশা", "অনুমোদিত: ${pending.summary}", "APPROVED")
                onExecuteApprovedAction(pending)
              } else if (approved is GuardDecision.Block) {
                appendLog("রিশা", "ব্লক: ${approved.reason}", "BLOCK")
              }
            },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(text = stringResource(R.string.security_confirm_approve))
          }
        },
        dismissButton = {
          TextButton(
            onClick = {
              state = state.copy(pendingConfirmation = null)
              appendLog("রিশা", "অ্যাকশন বাতিল করা হয়েছে।", "CANCELLED")
            },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(text = stringResource(R.string.security_confirm_cancel))
          }
        },
      )
    }
  }
}
