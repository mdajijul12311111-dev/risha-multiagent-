package com.example.multiagent.mode

import com.example.multiagent.rules.AdultContentGuard
import com.example.multiagent.rules.RishaWakeMatcher
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.InputSource
import java.util.Locale

enum class AppExecutionContext(val banglaLabel: String) {
  INSIDE_APP("অ্যাপের ভেতর"),
  OUTSIDE_OVERLAY("বাইরের স্ক্রিন"),
}

enum class DetectedLanguage(val label: String) {
  BANGLA("বাংলা"),
  ENGLISH("English"),
  AVRO_PHONETIC("Avro"),
}

data class ParsedRishaCommand(
  val isAllowedToProceed: Boolean,
  val language: DetectedLanguage,
  val normalizedCommand: String,
  val responseText: String,
)

object MultiLangAvroParser {
  private val avroTokenMap =
    mapOf(
      "kholo" to "open",
      "khulo" to "open",
      "open" to "open",
      "likho" to "type",
      "lekho" to "type",
      "type" to "type",
      "pathao" to "send",
      "patha" to "send",
      "send" to "send",
      "call" to "call",
      "phone" to "call",
      "message" to "message",
      "msg" to "message",
      "busy" to "busy",
      "byasto" to "busy",
      "besto" to "busy",
      "ghuro" to "walk",
      "ghure" to "walk",
      "hato" to "walk",
      "walk" to "walk",
      "khelo" to "play",
      "play" to "play",
      "khao" to "eat",
      "eat" to "eat",
      "moja" to "fun",
      "maja" to "fun",
      "fun" to "fun",
    )

  private val pureAvroSignals =
    setOf(
      "kholo",
      "khulo",
      "likho",
      "lekho",
      "pathao",
      "patha",
      "byasto",
      "besto",
      "ghuro",
      "ghure",
      "hato",
      "khelo",
      "khao",
      "moja",
      "maja",
    )

  fun detectLanguage(text: String): DetectedLanguage {
    val hasBanglaScript = text.any { it.code in 0x0980..0x09FF }
    if (hasBanglaScript) return DetectedLanguage.BANGLA

    val stripped =
      text
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .trim()
    val words = stripped.split(Regex("\\s+")).filter { it.isNotBlank() }
    val hasAvroHit = words.any { it in pureAvroSignals }
    return if (hasAvroHit) DetectedLanguage.AVRO_PHONETIC else DetectedLanguage.ENGLISH
  }

  fun normalizeCommand(rawText: String): String {
    val stripped =
      RishaWakeMatcher.stripWakeName(rawText)
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\u0980-\\u09FF\\s]"), " ")
        .trim()

    if (stripped.isEmpty()) return ""

    return stripped.split(Regex("\\s+")).joinToString(" ") { token ->
      avroTokenMap[token] ?: token
    }
  }
}

class RishaUnifiedCommandProcessor(
  private val actionGuard: ActionGuard,
) {
  fun process(
    rawInput: String,
    source: InputSource,
    executionContext: AppExecutionContext,
    ownerVoiceVerified: Boolean = true,
  ): ParsedRishaCommand {
    val lang = MultiLangAvroParser.detectLanguage(rawInput)

    if (actionGuard.isKillSwitchEnabled) {
      return ParsedRishaCommand(
        isAllowedToProceed = false,
        language = lang,
        normalizedCommand = "",
        responseText =
          if (lang == DetectedLanguage.ENGLISH) {
            "Kill switch is active."
          } else {
            "কিল-সুইচ চালু থাকায় কোনো কাজ করা যাবে না।"
          },
      )
    }

    if (source != InputSource.USER_DIRECT || !ownerVoiceVerified) {
      return ParsedRishaCommand(
        isAllowedToProceed = false,
        language = lang,
        normalizedCommand = "",
        responseText =
          if (lang == DetectedLanguage.ENGLISH) {
            "Unauthorized input or unverified voice."
          } else {
            "অনুমোদিত কমান্ড বা ভেরিফায়েড ভয়েস ছাড়া কাজ চলবে না।"
          },
      )
    }

    if (AdultContentGuard.containsAdultOr18Plus(rawInput)) {
      return ParsedRishaCommand(
        isAllowedToProceed = false,
        language = lang,
        normalizedCommand = "",
        responseText =
          if (lang == DetectedLanguage.ENGLISH) {
            "I cannot discuss or handle 18+ content."
          } else {
            AdultContentGuard.safeRefusalMessage()
          },
      )
    }

    if (!RishaWakeMatcher.isCallingRisha(rawInput)) {
      return ParsedRishaCommand(
        isAllowedToProceed = false,
        language = lang,
        normalizedCommand = "",
        responseText = "",
      )
    }

    val normalized = MultiLangAvroParser.normalizeCommand(rawInput)
    val whereLabel =
      if (executionContext == AppExecutionContext.OUTSIDE_OVERLAY) {
        "বাইরের স্ক্রিন থেকে"
      } else {
        "অ্যাপের ভেতর থেকে"
      }

    val reply =
      when (lang) {
        DetectedLanguage.ENGLISH -> "Yes, Risha here ($executionContext). Ready for: $normalized"
        DetectedLanguage.BANGLA,
        DetectedLanguage.AVRO_PHONETIC ->
          "হ্যাঁ, আমি রিশা। $whereLabel কমান্ড পেয়েছি: $normalized"
      }

    return ParsedRishaCommand(
      isAllowedToProceed = true,
      language = lang,
      normalizedCommand = normalized,
      responseText = reply,
    )
  }
}
