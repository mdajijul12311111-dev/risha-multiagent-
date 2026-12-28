package com.example.multiagent.voice

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.step2.VoiceProfile
import java.util.Locale

private const val VAPI_WIDGET_TEMPLATE =
  """<!-- Elena / Ethan Web Voice Widget (Replace placeholders with your own Vapi.ai public key & assistant ID) -->
<script>
  var vapiInstance = null;
  const assistant = "YOUR_ASSISTANT_ID";
  const apiKey = "YOUR_VAPI_PUBLIC_KEY";
  (function (d, t) {
    var g = document.createElement(t), s = d.getElementsByTagName(t)[0];
    g.src = "https://cdn.jsdelivr.net/gh/VapiAI/html-script-tag@latest/dist/assets/index.js";
    g.defer = true; g.async = true;
    s.parentNode.insertBefore(g, s);
    g.onload = function () {
      vapiInstance = window.vapiSDK.run({ apiKey, assistant, config: { position: "bottom-right" } });
    };
  })(document, "script");
</script>"""

/**
 * Reusable in-app voice customization controls for Settings (persona, 0.9x-1.2x speed, ambience).
 */
@Composable
fun VoiceCustomizationControls(
  voiceProfile: VoiceProfile,
  voiceSpeed: Float,
  ambienceMode: AmbienceMode,
  onSelectVoiceProfile: (VoiceProfile) -> Unit,
  onChangeVoiceSpeed: (Float) -> Unit,
  onSelectAmbienceMode: (AmbienceMode) -> Unit,
  onPreviewVoice: () -> Unit,
  ttsProxyUrl: String = "",
  onSaveTtsProxyUrl: (String) -> Unit = {},
) {
  val speedLabel = String.format(Locale.US, "%.2fx", voiceSpeed.coerceIn(0.9f, 1.2f))
  var proxyDraft by remember(ttsProxyUrl) { mutableStateOf(ttsProxyUrl) }
  var proxyStatus by remember { mutableStateOf<String?>(null) }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = "কণ্ঠস্বর নির্বাচন (Persona)",
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = voiceProfile == VoiceProfile.FEMALE,
        onClick = { onSelectVoiceProfile(VoiceProfile.FEMALE) },
        label = { Text("Elena (নারী)") },
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_voice_female_chip"),
      )
      FilterChip(
        selected = voiceProfile == VoiceProfile.MALE,
        onClick = { onSelectVoiceProfile(VoiceProfile.MALE) },
        label = { Text("Ethan (পুরুষ)") },
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_voice_male_chip"),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "কথা বলার গতি (Speed)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = speedLabel,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      value = voiceSpeed.coerceIn(0.9f, 1.2f),
      onValueChange = { onChangeVoiceSpeed(it.coerceIn(0.9f, 1.2f)) },
      valueRange = 0.9f..1.2f,
      steps = 5,
      modifier = Modifier.fillMaxWidth().testTag("settings_voice_speed_slider"),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text("0.9x (ধীর)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text("1.0x (স্বাভাবিক)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text("1.2x (দ্রুত)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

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
          onClick = { onSelectAmbienceMode(mode) },
          label = { Text(mode.labelBn) },
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 48.dp)
              .testTag("settings_ambience_${mode.storageKey.lowercase()}_chip"),
        )
      }
    }
    Text(
      text = ambienceMode.descBn,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    OutlinedButton(
      onClick = onPreviewVoice,
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_voice_preview_button"),
    ) {
      Icon(
        imageVector = Icons.Outlined.PlayArrow,
        contentDescription = "কণ্ঠস্বর টেস্ট করুন",
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text("কণ্ঠস্বর ও গতি টেস্ট করুন")
    }

    Text(
      text = "নিউরাল বাংলা TTS প্রক্সি URL (ঐচ্ছিক HTTPS)",
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
    OutlinedTextField(
      value = proxyDraft,
      onValueChange = {
        proxyDraft = it
        proxyStatus = null
      },
      label = { Text("https://your-tts-proxy.example/speak") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("settings_tts_proxy_input"),
    )
    Text(
      text =
        proxyStatus
          ?: if (ttsProxyUrl.isNotBlank()) "HTTPS প্রক্সি সক্রিয় (ব্যর্থ হলে লোকাল বাংলা TTS চলবে)।"
          else "ফাঁকা রাখলে লোকাল Android বাংলা TTS স্বয়ংক্রিয়ভাবে চলবে।",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = {
          proxyDraft = ""
          onSaveTtsProxyUrl("")
          proxyStatus = "লোকাল বাংলা TTS মোডে ফেরত নেওয়া হয়েছে।"
        },
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_tts_proxy_clear_button"),
      ) {
        Text("লোকাল TTS")
      }
      Button(
        onClick = {
          val candidate = proxyDraft.trim()
          if (candidate.isEmpty() || RealisticVoiceProtocol.isValidHttpsEndpoint(candidate)) {
            onSaveTtsProxyUrl(candidate)
            proxyStatus =
              if (candidate.isEmpty()) "লোকাল বাংলা TTS সংরক্ষিত।"
              else "HTTPS প্রক্সি সংরক্ষিত হয়েছে।"
          } else {
            proxyStatus = "শুধু বৈধ https:// URL দিন (HTTP অনুমোদিত নয়)।"
          }
        },
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_tts_proxy_save_button"),
      ) {
        Text("সংরক্ষণ")
      }
    }
  }
}

/**
 * Dashboard card documenting No-Code Bangla Customer Service Voice setup (Vapi/Retell/Voiceflow)
 * with clear honesty boundary and copyable Web Widget template.
 */
@Composable
fun NoCodeVoiceSetupCard(
  voiceProfile: VoiceProfile,
  voiceSpeed: Float,
  ambienceMode: AmbienceMode,
  onPreviewVoice: () -> Unit,
) {
  val context = LocalContext.current
  var copiedNotice by remember { mutableStateOf(false) }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("nocode_voice_setup_card"),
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
          imageVector = Icons.Outlined.RecordVoiceOver,
          contentDescription = "কাস্টমার সার্ভিস বাংলা ভয়েস সেটআপ",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = "কাস্টমার সার্ভিস বাংলা ভয়েস (No-Code)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Text(
        text =
          "কোডিং ছাড়াই Elena / Ethan-এর মতো স্পষ্ট বাংলা কণ্ঠে কাস্টমার সার্ভিস চালু করতে নিচের রেডিমেড প্ল্যাটফর্মগুলো ব্যবহার করা যায়:",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      SetupBulletRow(
        icon = Icons.Outlined.GraphicEq,
        title = "১. Vapi.ai বা Retell AI (STT + TTS)",
        body =
          "Transcriber (STT)-এ Deepgram বা OpenAI নিয়ে ভাষা Bengali (bn) দিন। Voice (TTS)-এ ElevenLabs Multilingual v2 বেছে নিলে মানুষের মতো স্পষ্ট বাংলায় কথা বলবে।",
      )

      SetupBulletRow(
        icon = Icons.Outlined.Web,
        title = "২. ওয়েবসাইটে ভয়েস বাটন (Web Widget)",
        body =
          "Voiceflow বা Vapi Web Widget স্ক্রিপ্ট কপি করে আপনার ওয়েবসাইটে বসালে নিচে ভাসমান মাইক্রোফোন বাটন যুক্ত হবে।",
      )

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          val persona = if (voiceProfile == VoiceProfile.FEMALE) "Elena (নারী)" else "Ethan (পুরুষ)"
          val speedText = String.format(Locale.US, "%.2fx", voiceSpeed.coerceIn(0.9f, 1.2f))
          Text(
            text = "বর্তমান অ্যাপ সেটিং: $persona • গতি $speedText • ব্যাকগ্রাউন্ড ${ambienceMode.labelBn}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              "নোট: Vapi, Retell, Deepgram ও ElevenLabs আলাদা থার্ড-পার্টি ক্লাউড অ্যাকাউন্টে চলে। এই অ্যাপে রিয়েল-টাইম ভয়েস পার্সোনা, গতি (0.9x–1.2x) ও অফিস/সাই-ফাই সাউন্ড লোকালি কাজ করে।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            runCatching {
              val clipboard =
                context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              clipboard?.setPrimaryClip(
                ClipData.newPlainText("Elena Ethan Voice Widget", VAPI_WIDGET_TEMPLATE)
              )
              copiedNotice = true
            }
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("copy_voice_widget_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.ContentCopy,
            contentDescription = "ওয়েব উইজেট কোড কপি করুন",
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(if (copiedNotice) "কপি হয়েছে!" else "উইজেট কোড কপি")
        }

        Button(
          onClick = onPreviewVoice,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("card_voice_preview_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.PlayArrow,
            contentDescription = "কণ্ঠ টেস্ট করুন",
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text("কণ্ঠ শুনুন")
        }
      }
    }
  }
}

@Composable
private fun SetupBulletRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  body: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = title,
      tint = MaterialTheme.colorScheme.secondary,
      modifier = Modifier.padding(top = 2.dp).size(18.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
