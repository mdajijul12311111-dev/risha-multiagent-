package com.example.multiagent.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.settings.AppPreferences
import com.example.multiagent.step2.VoiceProfile
import com.example.multiagent.voice.AmbienceMode
import com.example.multiagent.voice.SecurityThresholds
import com.example.multiagent.voice.TalkMode
import com.example.multiagent.voice.TalkSessionPolicy
import java.util.Locale
import kotlin.math.roundToInt

data class PersonaSecuritySettingsState(
  val voiceProfile: VoiceProfile = VoiceProfile.FEMALE,
  val voiceSpeed: Float = 1.0f,
  val ambienceMode: AmbienceMode = AmbienceMode.OFF,
  val ttsProxyUrl: String = "",
  val commandTimeoutSec: Int = AppPreferences.DEFAULT_COMMAND_TIMEOUT_SEC,
  val hangoutTimeoutSec: Int = AppPreferences.DEFAULT_HANGOUT_TIMEOUT_SEC,
  val liveCallTimeoutSec: Int = AppPreferences.DEFAULT_LIVE_TIMEOUT_SEC,
  val mediumTrustThreshold: Float = AppPreferences.DEFAULT_MEDIUM_TRUST,
  val highTrustThreshold: Float = AppPreferences.DEFAULT_HIGH_TRUST,
)

private fun formatDurationLabel(totalSeconds: Int): String {
  if (totalSeconds < 60) return "${totalSeconds}s"
  val mins = totalSeconds / 60
  val secs = totalSeconds % 60
  return if (secs == 0) "${mins}m" else "${mins}m ${secs}s"
}

@Composable
fun PersonaAndSecuritySettingsScreen(
  initialState: PersonaSecuritySettingsState,
  onSave: (PersonaSecuritySettingsState) -> Unit,
  onPreviewVoice: (VoiceProfile, Float) -> Unit,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
  onApplyThresholdsLive: ((mediumTrust: Float, highTrust: Float) -> Unit)? = null,
  biometricEnrollmentContent: (@Composable () -> Unit)? = null,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  var voiceProfile by remember(initialState.voiceProfile) { mutableStateOf(initialState.voiceProfile) }
  var voiceSpeed by remember(initialState.voiceSpeed) { mutableFloatStateOf(initialState.voiceSpeed.coerceIn(0.9f, 1.2f)) }
  var ambienceMode by remember(initialState.ambienceMode) { mutableStateOf(initialState.ambienceMode) }
  var proxyDraft by remember(initialState.ttsProxyUrl) { mutableStateOf(initialState.ttsProxyUrl) }
  var proxyError by remember { mutableStateOf<String?>(null) }

  var commandTimeoutSec by remember(initialState.commandTimeoutSec) { mutableIntStateOf(initialState.commandTimeoutSec.coerceIn(3, 30)) }
  var hangoutTimeoutSec by remember(initialState.hangoutTimeoutSec) { mutableIntStateOf(initialState.hangoutTimeoutSec.coerceIn(30, 600)) }
  var liveCallTimeoutSec by remember(initialState.liveCallTimeoutSec) { mutableIntStateOf(initialState.liveCallTimeoutSec.coerceIn(60, 1_800)) }

  val initialNorm = remember(initialState.mediumTrustThreshold, initialState.highTrustThreshold) {
    SecurityThresholds.normalize(initialState.mediumTrustThreshold, initialState.highTrustThreshold)
  }
  var mediumTrust by remember(initialNorm) { mutableFloatStateOf(initialNorm.mediumTrust) }
  var highTrust by remember(initialNorm) { mutableFloatStateOf(initialNorm.highTrust) }
  var savedBanner by remember { mutableStateOf<String?>(null) }
  var showThresholdTunerDialog by remember { mutableStateOf(false) }

  val draftState =
    PersonaSecuritySettingsState(
      voiceProfile = voiceProfile,
      voiceSpeed = voiceSpeed,
      ambienceMode = ambienceMode,
      ttsProxyUrl = proxyDraft.trim(),
      commandTimeoutSec = commandTimeoutSec,
      hangoutTimeoutSec = hangoutTimeoutSec,
      liveCallTimeoutSec = liveCallTimeoutSec,
      mediumTrustThreshold = mediumTrust,
      highTrustThreshold = highTrust,
    )
  val validation = remember(draftState) { PersonaSettingsValidator.validate(draftState) }
  val activeProxyError = proxyError ?: validation.proxyUrlError

  val isEthanProfile = voiceProfile == VoiceProfile.MALE
  val cmdTiming = TalkSessionPolicy.timingWithOverride(TalkMode.COMMAND_ONLY, commandTimeoutSec)
  val hangTiming = TalkSessionPolicy.timingWithOverride(TalkMode.HANGOUT_CHAT, hangoutTimeoutSec)
  val liveTiming = TalkSessionPolicy.timingWithOverride(TalkMode.LIVE_CALL, liveCallTimeoutSec)

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 600.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (onBack != null) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("persona_settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "পেছনে ফিরুন",
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Persona, Proxy & Security",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Ethan ও Elena ভয়েস, HTTPS প্রক্সি, সেশন টাইমআউট ও নিরাপত্তা থ্রেশহোল্ড",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 1. Ethan & Elena Voice Personas
      SettingsSectionCard(
        icon = Icons.Outlined.RecordVoiceOver,
        title = "Ethan ও Elena ভয়েস প্রোফাইল",
        testTag = "settings_persona_card",
      ) {
        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          PremiumOrbView(
            isSpeaking = false,
            isEthanProfile = isEthanProfile,
            modifier = Modifier.size(132.dp),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = voiceProfile == VoiceProfile.FEMALE,
            onClick = {
              voiceProfile = VoiceProfile.FEMALE
              savedBanner = null
            },
            label = { Text("Elena (নারী)") },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cfg_persona_elena_chip"),
          )
          FilterChip(
            selected = voiceProfile == VoiceProfile.MALE,
            onClick = {
              voiceProfile = VoiceProfile.MALE
              savedBanner = null
            },
            label = { Text("Ethan (পুরুষ)") },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cfg_persona_ethan_chip"),
          )
        }
        LabeledSliderRow(
          label = "কথা বলার গতি (Speed)",
          valueText = String.format(Locale.US, "%.2fx", voiceSpeed),
        )
        Slider(
          value = voiceSpeed,
          onValueChange = {
            voiceSpeed = it.coerceIn(0.9f, 1.2f)
            savedBanner = null
          },
          valueRange = 0.9f..1.2f,
          steps = 5,
          modifier = Modifier.fillMaxWidth().testTag("cfg_voice_speed_slider"),
        )
        Text(
          text = "ব্যাকগ্রাউন্ড সাউন্ড (Ambience)",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AmbienceMode.entries.forEach { mode ->
            FilterChip(
              selected = ambienceMode == mode,
              onClick = {
                ambienceMode = mode
                savedBanner = null
              },
              label = { Text(mode.labelBn) },
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("cfg_ambience_${mode.storageKey.lowercase()}_chip"),
            )
          }
        }
        OutlinedButton(
          onClick = { onPreviewVoice(voiceProfile, voiceSpeed) },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cfg_preview_voice_button"),
        ) {
          Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isEthanProfile) "Ethan ভয়েস টেস্ট" else "Elena ভয়েস টেস্ট")
        }
      }

      // 2. HTTPS Proxy Endpoint URL
      SettingsSectionCard(
        icon = Icons.Outlined.CloudQueue,
        title = "নিউরাল TTS প্রক্সি URL (HTTPS)",
        testTag = "settings_proxy_card",
      ) {
        OutlinedTextField(
          value = proxyDraft,
          onValueChange = {
            proxyDraft = it
            proxyError = PersonaSettingsValidator.validateProxyUrl(it)
            savedBanner = null
          },
          label = { Text("https://your-tts-proxy.example/speak") },
          singleLine = true,
          isError = activeProxyError != null,
          modifier = Modifier.fillMaxWidth().testTag("cfg_proxy_url_input"),
        )
        Text(
          text =
            activeProxyError
              ?: "ফাঁকা রাখলে বা প্রক্সি সাড়া না দিলে স্বয়ংক্রিয়ভাবে লোকাল বাংলা TTS চলবে। শুধু https:// অনুমোদিত।",
          style = MaterialTheme.typography.bodySmall,
          color =
            if (activeProxyError != null) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("cfg_proxy_validation_text"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              proxyDraft = ""
              proxyError = null
              savedBanner = null
            },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cfg_proxy_clear_button"),
          ) {
            Text("লোকাল TTS ব্যবহার")
          }
        }
      }

      // 3. Talk Session Timeouts
      SettingsSectionCard(
        icon = Icons.Outlined.Timer,
        title = "টক সেশন টাইমআউট (TalkSessionPolicy)",
        testTag = "settings_timeouts_card",
      ) {
        LabeledSliderRow(
          label = "Command মোড (বিরতি ${cmdTiming.silencePauseSeconds}s • সতর্কতা ${cmdTiming.softWarningSeconds}s)",
          valueText = formatDurationLabel(commandTimeoutSec),
        )
        Slider(
          value = commandTimeoutSec.toFloat(),
          onValueChange = {
            commandTimeoutSec = it.roundToInt().coerceIn(3, 30)
            savedBanner = null
          },
          valueRange = 3f..30f,
          modifier = Modifier.fillMaxWidth().testTag("cfg_timeout_command_slider"),
        )

        LabeledSliderRow(
          label = "Hangout চ্যাট (বিরতি ${hangTiming.silencePauseSeconds}s • সতর্কতা ${hangTiming.softWarningSeconds}s)",
          valueText = formatDurationLabel(hangoutTimeoutSec),
        )
        Slider(
          value = hangoutTimeoutSec.toFloat(),
          onValueChange = {
            hangoutTimeoutSec = (it / 15f).roundToInt().times(15).coerceIn(30, 600)
            savedBanner = null
          },
          valueRange = 30f..600f,
          modifier = Modifier.fillMaxWidth().testTag("cfg_timeout_hangout_slider"),
        )

        LabeledSliderRow(
          label = "Live Call (বিরতি ${liveTiming.silencePauseSeconds}s • সতর্কতা ${liveTiming.softWarningSeconds}s)",
          valueText = formatDurationLabel(liveCallTimeoutSec),
        )
        Slider(
          value = liveCallTimeoutSec.toFloat(),
          onValueChange = {
            liveCallTimeoutSec = (it / 30f).roundToInt().times(30).coerceIn(60, 1_800)
            savedBanner = null
          },
          valueRange = 60f..1_800f,
          modifier = Modifier.fillMaxWidth().testTag("cfg_timeout_live_slider"),
        )

        validation.timeoutError?.let { err ->
          Text(
            text = err,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("cfg_timeout_validation_text"),
          )
        }

        OutlinedButton(
          onClick = {
            commandTimeoutSec = AppPreferences.DEFAULT_COMMAND_TIMEOUT_SEC
            hangoutTimeoutSec = AppPreferences.DEFAULT_HANGOUT_TIMEOUT_SEC
            liveCallTimeoutSec = AppPreferences.DEFAULT_LIVE_TIMEOUT_SEC
            savedBanner = null
          },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cfg_reset_timeouts_button"),
        ) {
          Text("ডিফল্ট টাইমআউট ফিরিয়ে আনুন")
        }
      }

      // 4. Security Thresholds
      SettingsSectionCard(
        icon = Icons.Outlined.Security,
        title = "নিরাপত্তা থ্রেশহোল্ড (SafeVoiceExecutor)",
        testTag = "settings_thresholds_card",
      ) {
        LabeledSliderRow(
          label = "মাঝারি ট্রাস্ট (এর নিচে Fail-Closed ব্লক)",
          valueText = "${(mediumTrust * 100).roundToInt()}%",
        )
        Slider(
          value = mediumTrust,
          onValueChange = {
            val norm = SecurityThresholds.normalize(medium = it, high = highTrust)
            mediumTrust = norm.mediumTrust
            highTrust = norm.highTrust
            savedBanner = null
          },
          valueRange = 0.50f..0.90f,
          modifier = Modifier.fillMaxWidth().testTag("cfg_threshold_medium_slider"),
        )

        LabeledSliderRow(
          label = "উচ্চ ট্রাস্ট (এর নিচে ড্রাফটে কনফার্মেশন)",
          valueText = "${(highTrust * 100).roundToInt()}%",
        )
        Slider(
          value = highTrust,
          onValueChange = {
            val norm = SecurityThresholds.normalize(medium = mediumTrust, high = it)
            mediumTrust = norm.mediumTrust
            highTrust = norm.highTrust
            savedBanner = null
          },
          valueRange = 0.70f..0.98f,
          modifier = Modifier.fillMaxWidth().testTag("cfg_threshold_high_slider"),
        )

        Text(
          text =
            "• ${(mediumTrust * 100).roundToInt()}% এর নিচে: ব্লকড\n" +
              "• ${(mediumTrust * 100).roundToInt()}%–${(highTrust * 100).roundToInt()}%: মাঝারি কাজে কনফার্মেশন\n" +
              "• HIGH রিস্ক কাজ সবসময় কনফার্মেশন চাইবে; Kill Switch কখনো ব্লক হবে না।",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        validation.thresholdError?.let { err ->
          Text(
            text = err,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("cfg_threshold_validation_text"),
          )
        }

        Button(
          onClick = { showThresholdTunerDialog = true },
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("open_threshold_tuner_dialog_button"),
        ) {
          Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("সূক্ষ্ম থ্রেশহোল্ড টিউনার (রিয়েল-টাইম)")
        }

        OutlinedButton(
          onClick = {
            mediumTrust = AppPreferences.DEFAULT_MEDIUM_TRUST
            highTrust = AppPreferences.DEFAULT_HIGH_TRUST
            savedBanner = null
          },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cfg_reset_thresholds_button"),
        ) {
          Text("ডিফল্ট থ্রেশহোল্ড ফিরিয়ে আনুন")
        }
      }

      biometricEnrollmentContent?.invoke()

      savedBanner?.let { msg ->
        Text(
          text = msg,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.tertiary,
        )
      }

      if (!validation.isValid) {
        Text(
          text =
            validation.proxyUrlError
              ?: validation.timeoutError
              ?: validation.thresholdError
              ?: "সেটিংস সংরক্ষণের আগে ইনপুটগুলো ঠিক করুন।",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.testTag("cfg_form_validation_banner"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            val defaults = PersonaSettingsValidator.defaults()
            voiceProfile = defaults.voiceProfile
            voiceSpeed = defaults.voiceSpeed
            ambienceMode = defaults.ambienceMode
            proxyDraft = defaults.ttsProxyUrl
            proxyError = null
            commandTimeoutSec = defaults.commandTimeoutSec
            hangoutTimeoutSec = defaults.hangoutTimeoutSec
            liveCallTimeoutSec = defaults.liveCallTimeoutSec
            mediumTrust = defaults.mediumTrustThreshold
            highTrust = defaults.highTrustThreshold
            savedBanner = "সব মান ডিফল্টে রিসেট হয়েছে। সংরক্ষণ করতে Save চাপুন।"
          },
          modifier =
            Modifier.weight(1f).heightIn(min = 52.dp).testTag("cfg_reset_all_defaults_button"),
        ) {
          Text("ডিফল্ট রিসেট", fontWeight = FontWeight.SemiBold)
        }

        Button(
          onClick = {
            val check = PersonaSettingsValidator.validate(draftState)
            if (!check.isValid) {
              proxyError = check.proxyUrlError
              savedBanner = null
              return@Button
            }
            val normalizedThresholds = SecurityThresholds.normalize(mediumTrust, highTrust)
            val safeState =
              draftState.copy(
                voiceSpeed = voiceSpeed.coerceIn(0.9f, 1.2f),
                ttsProxyUrl = proxyDraft.trim(),
                commandTimeoutSec =
                  commandTimeoutSec.coerceIn(
                    PersonaSettingsValidator.MIN_COMMAND_TIMEOUT_SEC,
                    PersonaSettingsValidator.MAX_COMMAND_TIMEOUT_SEC,
                  ),
                hangoutTimeoutSec =
                  hangoutTimeoutSec.coerceIn(
                    PersonaSettingsValidator.MIN_HANGOUT_TIMEOUT_SEC,
                    PersonaSettingsValidator.MAX_HANGOUT_TIMEOUT_SEC,
                  ),
                liveCallTimeoutSec =
                  liveCallTimeoutSec.coerceIn(
                    PersonaSettingsValidator.MIN_LIVE_TIMEOUT_SEC,
                    PersonaSettingsValidator.MAX_LIVE_TIMEOUT_SEC,
                  ),
                mediumTrustThreshold = normalizedThresholds.mediumTrust,
                highTrustThreshold = normalizedThresholds.highTrust,
              )
            onSave(safeState)
            proxyError = null
            savedBanner = "সব সেটিংস সংরক্ষিত ও সক্রিয় করা হয়েছে।"
          },
          enabled = validation.isValid,
          modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("cfg_save_all_button"),
        ) {
          Text("সংরক্ষণ করুন", fontWeight = FontWeight.Bold)
        }
      }
    }
  }

  if (showThresholdTunerDialog) {
    ThresholdBoundaryDialog(
      initialMediumTrust = mediumTrust,
      initialHighTrust = highTrust,
      onDismiss = { showThresholdTunerDialog = false },
      onApply = { newMedium, newHigh ->
        mediumTrust = newMedium
        highTrust = newHigh
        showThresholdTunerDialog = false
        onApplyThresholdsLive?.invoke(newMedium, newHigh)
        savedBanner =
          "থ্রেশহোল্ড আপডেট হয়েছে: ${(newMedium * 100).roundToInt()}% / ${(newHigh * 100).roundToInt()}%।"
      },
    )
  }
}

@Composable
private fun SettingsSectionCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  testTag: String,
  content: @Composable () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      content()
    }
  }
}

@Composable
private fun LabeledSliderRow(
  label: String,
  valueText: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f).padding(end = 8.dp),
    )
    Text(
      text = valueText,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
  }
}
