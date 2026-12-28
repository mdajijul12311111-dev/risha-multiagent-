package com.example.multiagent.pipeline

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.call.CallCommandRequest
import com.example.multiagent.call.VoiceCallControlManager
import com.example.multiagent.emotion.RisaEmotion
import com.example.multiagent.emotion.RisaEmotionEngine
import com.example.multiagent.messaging.MessageCommandRequest
import com.example.multiagent.messaging.SmartMessagingManager
import com.example.multiagent.step1.SystemUtilityActions
import com.example.multiagent.step1.SystemUtilityRequest
import java.util.Locale

enum class PipelineStage(val stepNo: Int, val titleBn: String) {
  WAKE_TRIGGER(1, "ধাপ ১: ওয়েক ওয়ার্ড / ট্রিগার"),
  AUDIO_VAD(2, "ধাপ ২: অডিও ক্যাপচার ও VAD"),
  STT_ASR(3, "ধাপ ৩: Speech-to-Text (ASR)"),
  NLU_SENTIMENT(4, "ধাপ ৪: ইমোশন ও মাল্টি-ইনটেন্ট বিশ্লেষণ"),
  TOOL_EXECUTION(5, "ধাপ ৫: টুল কলিং (JSON ফাংশন)"),
  EMPATHETIC_REPLY(6, "ধাপ ৬: সহানুভূতিশীল উত্তর তৈরি"),
  EMOTIONAL_TTS(7, "ধাপ ৭: আবেগপূর্ণ TTS (Pitch/Speed)"),
}

data class PipelineTraceStep(
  val stage: PipelineStage,
  val statusBn: String,
  val detailBn: String,
  val elapsedMs: Long,
)

data class MultiIntentActionPlan(
  val emotion: RisaEmotion,
  val utilityRequests: List<SystemUtilityRequest>,
  val messageRequest: MessageCommandRequest?,
  val callRequest: CallCommandRequest?,
  val toolCallJsonSummary: String,
  val empatheticReplyBn: String,
  val ttsPitch: Float,
  val ttsRate: Float,
  val trace: List<PipelineTraceStep>,
) {
  val hasAnyToolAction: Boolean
    get() = utilityRequests.isNotEmpty() || messageRequest != null || callRequest != null
}

object MultiIntentPipelineEngine {

  fun splitCompoundClauses(rawText: String): List<String> {
    val cleaned = rawText.trim().trimEnd('।', '.', '!')
    if (cleaned.isBlank()) return emptyList()
    return cleaned
      .split(Regex("\\s+(?:আর|এবং|and|also)\\s+|[,;]+", RegexOption.IGNORE_CASE))
      .map { it.trim() }
      .filter { it.isNotBlank() }
  }

  private fun parseNaturalYoutubePlayClause(clause: String): SystemUtilityRequest.Search? {
    val lower = clause.lowercase(Locale.ROOT)
    val mentionsYoutube = lower.contains("ইউটিউব") || lower.contains("youtube")
    val mentionsPlayOrSong =
      lower.contains("গান") ||
        lower.contains("চালা") ||
        lower.contains("চালিয়ে") ||
        lower.contains("চালিয়ে") ||
        lower.contains("play") ||
        lower.contains("song") ||
        lower.contains("music")
    if (!mentionsYoutube || !mentionsPlayOrSong) return null

    val query =
      clause
        .replace(
          Regex("(?i)(ইউটিউবে|ইউটিউব|youtube|একটা|একটি|মতো|মত|চালিয়ে দাও|চালিয়ে দাও|চালাও|দাও|play|open)"),
          " ",
        )
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { "মন ভালো করার গান" }
    return SystemUtilityRequest.Search(query = query, onYoutube = true)
  }

  fun buildActionPlan(
    context: Context?,
    rawText: String,
    repeatedQuestion: Boolean = false,
  ): MultiIntentActionPlan {
    val startNs = System.nanoTime()
    val emotion = RisaEmotionEngine.detectEmotion(context, rawText, repeatedQuestion)
    val clauses = splitCompoundClauses(rawText)

    val utilities = mutableListOf<SystemUtilityRequest>()
    var messageReq: MessageCommandRequest? = null
    var callReq: CallCommandRequest? = null

    for (clause in clauses) {
      val naturalYt = parseNaturalYoutubePlayClause(clause)
      if (naturalYt != null) {
        if (utilities.none { it is SystemUtilityRequest.Search && it.onYoutube }) {
          utilities.add(naturalYt)
        }
        continue
      }
      val parsedUtility = SystemUtilityActions.parseRequest(clause)
      if (parsedUtility != null && parsedUtility !in utilities) {
        utilities.add(parsedUtility)
      }
      if (messageReq == null) {
        messageReq = SmartMessagingManager.parseMessageCommand(clause)
      }
      if (callReq == null) {
        callReq = VoiceCallControlManager.parseCallCommand(clause)
      }
    }

    // Fallback check on whole sentence if clause split broke a message phrasing
    if (messageReq == null) {
      messageReq = SmartMessagingManager.parseMessageCommand(rawText)
    }

    val toolEntries = buildList {
      utilities.forEach { req ->
        when (req) {
          is SystemUtilityRequest.Search ->
            add(
              """{"tool":"${if (req.onYoutube) "youtube_search" else "web_search"}","query":"${escapeJson(req.query)}"}"""
            )
          is SystemUtilityRequest.AdjustVolume ->
            add("""{"tool":"adjust_volume","increase":${req.increase}}""")
          SystemUtilityRequest.OpenInternetPanel -> add("""{"tool":"open_wifi_panel"}""")
          SystemUtilityRequest.OpenBluetoothSettings -> add("""{"tool":"open_bluetooth"}""")
          SystemUtilityRequest.OpenDisplaySettings -> add("""{"tool":"open_brightness_settings"}""")
          SystemUtilityRequest.OpenCamera -> add("""{"tool":"open_camera"}""")
          is SystemUtilityRequest.OpenCalendarDraft ->
            add("""{"tool":"open_calendar_draft","title":"${escapeJson(req.title)}"}""")
          is SystemUtilityRequest.OpenGmailDraft ->
            add("""{"tool":"open_gmail_draft","subject":"${escapeJson(req.subject)}"}""")
          SystemUtilityRequest.OpenGallery -> add("""{"tool":"open_gallery"}""")
          SystemUtilityRequest.OpenDndSettings -> add("""{"tool":"open_dnd_settings"}""")
          is SystemUtilityRequest.SetAlarm ->
            add("""{"tool":"set_alarm","hour":${req.hour},"minute":${req.minute}}""")
          is SystemUtilityRequest.SetTimer ->
            add("""{"tool":"set_timer","seconds":${req.seconds}}""")
          is SystemUtilityRequest.ToggleTorch ->
            add("""{"tool":"toggle_torch","enabled":${req.enabled}}""")
          is SystemUtilityRequest.OpenMaps ->
            add("""{"tool":"open_maps","query":"${escapeJson(req.query)}"}""")
        }
      }
      messageReq?.let { m ->
        add(
          """{"tool":"send_message_draft","platform":"${m.platform.name}","to":"${escapeJson(m.rawTarget)}","body":"${escapeJson(m.bodyText)}","requiresConfirm":true}"""
        )
      }
      callReq?.let { c ->
        add(
          """{"tool":"phone_call_dialer","type":"${c.type.name}","to":"${escapeJson(c.rawTarget)}","requiresConfirm":true}"""
        )
      }
    }

    val toolJson = """{"emotion":"${emotion.name}","actions":[${toolEntries.joinToString(",")}]}"""

    val reply = buildEmpatheticReply(emotion, utilities, messageReq, callReq)
    val nluMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

    val trace =
      listOf(
        PipelineTraceStep(
          PipelineStage.WAKE_TRIGGER,
          "সক্রিয়",
          "Tap-to-Listen বা Elena/Ethan ট্রিগারে চালু (অফলাইন Porcupine আলাদা মডিউল)।",
          0L,
        ),
        PipelineTraceStep(
          PipelineStage.AUDIO_VAD,
          "সম্পন্ন",
          "মাইক dB পালস ও বিরতি/নীরবতা টাইমআউটে রেকর্ডিং থামে।",
          0L,
        ),
        PipelineTraceStep(
          PipelineStage.STT_ASR,
          "সম্পন্ন",
          "Android SpeechRecognizer (bn-BD / en-US) থেকে বাংলা টেক্সট পাওয়া গেছে।",
          0L,
        ),
        PipelineTraceStep(
          PipelineStage.NLU_SENTIMENT,
          "বিশ্লেষিত",
          "ইমোশন: ${emotion.labelBn} • শনাক্তকৃত কাজ: ${toolEntries.size}টি।",
          nluMs,
        ),
        PipelineTraceStep(
          PipelineStage.TOOL_EXECUTION,
          if (toolEntries.isNotEmpty()) "প্রস্তুত" else "প্রয়োজন নেই",
          if (messageReq != null || callReq != null) {
            "নিরাপদ Intent চালু ও মেসেজ/কলের জন্য Confirm প্রিভিউ খোলা হয়েছে।"
          } else if (utilities.isNotEmpty()) {
            "সিস্টেম Intent এক্সিকিউট করা হয়েছে।"
          } else {
            "কোনো ডিভাইস টুল কল লাগেনি।"
          },
          nluMs,
        ),
        PipelineTraceStep(
          PipelineStage.EMPATHETIC_REPLY,
          "তৈরি",
          "ইমোশন অনুযায়ী সহানুভূতিশীল বাংলা উত্তর প্রস্তুত।",
          nluMs,
        ),
        PipelineTraceStep(
          PipelineStage.EMOTIONAL_TTS,
          "টিউনড",
          "Pitch: ${"%.2f".format(emotion.pitchHint)} • Speed: ${"%.2f".format(emotion.rateHint)} (Android TTS)।",
          nluMs,
        ),
      )

    return MultiIntentActionPlan(
      emotion = emotion,
      utilityRequests = utilities,
      messageRequest = messageReq,
      callRequest = callReq,
      toolCallJsonSummary = toolJson,
      empatheticReplyBn = reply,
      ttsPitch = emotion.pitchHint,
      ttsRate = emotion.rateHint,
      trace = trace,
    )
  }

  private fun buildEmpatheticReply(
    emotion: RisaEmotion,
    utilities: List<SystemUtilityRequest>,
    messageReq: MessageCommandRequest?,
    callReq: CallCommandRequest?,
  ): String {
    val didYoutube = utilities.any { it is SystemUtilityRequest.Search && it.onYoutube }
    val parts = mutableListOf<String>()
    if (didYoutube) parts.add("ইউটিউবে একটি সুন্দর গান খুলে দিয়েছি")
    else if (utilities.isNotEmpty()) parts.add("আপনার নির্ধারিত ডিভাইস কাজটি চালু করেছি")
    if (messageReq != null) {
      parts.add("${messageReq.rawTarget}-কে ${messageReq.platform.labelBn} মেসেজের প্রিভিউ প্রস্তুত করেছি (Confirm চাপলে অ্যাপ খুলবে)")
    }
    if (callReq != null) {
      parts.add("${callReq.rawTarget}-কে কলের ডায়াল নিশ্চিতকরণ প্রস্তুত করেছি")
    }

    val summary = parts.joinToString(" এবং ")
    return when (emotion) {
      RisaEmotion.EMPATHY ->
        if (summary.isNotBlank()) {
          "মন খারাপ করবেন না, আমি $summary। চাইলে আমার সাথে মন খুলে কথা বলতে পারেন।"
        } else {
          "মন খারাপ করবেন না, আমি আপনার পাশে আছি। চাইলে একটু কথা বলতে পারেন।"
        }
      RisaEmotion.CAUTION ->
        if (summary.isNotBlank()) "সতর্কতার সাথে বলছি—আমি $summary। আগে স্ক্রিনে দেখে নিশ্চিত করুন।"
        else "সতর্ক থাকুন; ঝুঁকিপূর্ণ কমান্ড বা সংযোগ সমস্যায় আগে যাচাই করা জরুরি।"
      RisaEmotion.ENTHUSIASM ->
        if (summary.isNotBlank()) "দারুণ! আমি $summary!" else "অসাধারণ খবর! অভিনন্দন!"
      RisaEmotion.PROFESSIONAL ->
        if (summary.isNotBlank()) "সম্পন্ন হয়েছে: $summary।" else "প্রস্তুত আছি, নির্দেশ দিন।"
      RisaEmotion.WIT ->
        if (summary.isNotBlank()) "হালকা মুডে বলছি—আমি $summary। একটু বিশ্রামও নিন!"
        else "আমি তৈরি—একটু হাসুন, তারপর পরের কাজটি করা যাক!"
      RisaEmotion.INFINITE_PATIENCE ->
        if (summary.isNotBlank()) "জি, আমি $summary।" else "আমি শান্তভাবে শুনছি, বলুন কীভাবে সাহায্য করব।"
    }
  }

  private fun escapeJson(value: String): String {
    return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
  }
}

@Composable
fun PipelineTraceCard(
  trace: List<PipelineTraceStep>,
  toolJson: String,
  modifier: Modifier = Modifier,
) {
  val displayTrace =
    if (trace.isNotEmpty()) trace
    else MultiIntentPipelineEngine.buildActionPlan(null, "আমার মনটা ভালো নেই, ইউটিউবে গান চালিয়ে দাও আর আম্মুকে মেসেজ দাও যে আমি বাসায় আছি").trace

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "৭-ধাপের কমান্ড পাইপলাইন ট্রেস",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text =
          if (trace.isNotEmpty()) "সর্বশেষ মাল্টি-ইনটেন্ট কমান্ডের প্রকৃত ধাপসমূহ:"
          else "উদাহরণ প্রিভিউ (মাল্টি-ইনটেন্ট কমান্ড দিলে রিয়েল ট্রেস দেখাবে):",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      displayTrace.forEach { step ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = step.stage.titleBn,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = if (step.elapsedMs > 0) "${step.statusBn} · ${step.elapsedMs}ms" else step.statusBn,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Text(
              text = step.detailBn,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (toolJson.isNotBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = toolJson,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    }
  }
}
