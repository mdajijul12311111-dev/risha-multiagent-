package com.example.multiagent.master

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.multiagent.character.VoiceGender as CharacterVoiceGender
import java.util.Locale

enum class MasterInputSource {
  USER_DIRECT,
  REMOTE_UNVERIFIED,
}

enum class MasterAgentActionType {
  MAKE_CALL,
  SEND_MESSAGE,
  OPEN_URL,
  TYPE_TEXT,
  CLICK_UI,
}

data class MasterAgentActionRequest(
  val type: MasterAgentActionType,
  val source: MasterInputSource,
  val target: String,
  val payload: String = "",
  val summary: String,
  val requiresConfirmation: Boolean = false,
)

sealed class MasterGuardDecision {
  data object Allow : MasterGuardDecision()

  data class RequireConfirmation(val request: MasterAgentActionRequest) : MasterGuardDecision()

  data class Block(val reason: String) : MasterGuardDecision()
}

class MasterActionGuard(private val maxPerMinute: Int = 12) {
  var isKillSwitchEnabled: Boolean = false
  private val timestamps = mutableListOf<Long>()

  fun evaluate(
    req: MasterAgentActionRequest,
    nowMs: Long = System.currentTimeMillis(),
  ): MasterGuardDecision {
    if (isKillSwitchEnabled) {
      return MasterGuardDecision.Block("TERMINATE / কিল-সুইচ চালু থাকায় অ্যাকশন বন্ধ আছে।")
    }
    if (req.source != MasterInputSource.USER_DIRECT) {
      return MasterGuardDecision.Block("শুধু সরাসরি ইউজার ইনপুট অনুমোদিত।")
    }
    timestamps.removeAll { nowMs - it > 60_000L }
    if (timestamps.size >= maxPerMinute) {
      return MasterGuardDecision.Block("প্রতি মিনিটে সর্বোচ্চ কমান্ড সীমা পূর্ণ হয়েছে।")
    }
    if (req.requiresConfirmation) {
      return MasterGuardDecision.RequireConfirmation(req)
    }
    timestamps.add(nowMs)
    return MasterGuardDecision.Allow
  }

  fun approve(
    req: MasterAgentActionRequest,
    nowMs: Long = System.currentTimeMillis(),
  ): MasterGuardDecision {
    if (isKillSwitchEnabled) {
      return MasterGuardDecision.Block("TERMINATE চালু আছে।")
    }
    if (req.source != MasterInputSource.USER_DIRECT) {
      return MasterGuardDecision.Block("শুধু সরাসরি ইউজার ইনপুট অনুমোদিত।")
    }
    timestamps.removeAll { nowMs - it > 60_000L }
    if (timestamps.size >= maxPerMinute) {
      return MasterGuardDecision.Block("প্রতি মিনিটে সর্বোচ্চ কমান্ড সীমা পূর্ণ হয়েছে।")
    }
    timestamps.add(nowMs)
    return MasterGuardDecision.Allow
  }
}

object MasterAdultContentGuard {
  private val blockedTokens =
    listOf("18+", "adult", "porn", "sex", "nude", "nsfw", "পর্ন", "সেক্স", "অশ্লীল", "নগ্ন", "যৌন")

  fun isBlocked(text: String): Boolean {
    val lower = text.lowercase(Locale.ROOT)
    return blockedTokens.any { lower.contains(it) }
  }
}

class OwnerVoiceGuard(context: Context, private val threshold: Float = 0.80f) {
  private val prefs =
    context.applicationContext.getSharedPreferences("risha_voice_lock", Context.MODE_PRIVATE)

  var enrolledPhrase: String
    get() = prefs.getString("owner_phrase", "Elena আমি মালিক").orEmpty()
    set(value) = prefs.edit().putString("owner_phrase", value.trim()).apply()

  var currentMatchScore: Float
    get() = prefs.getFloat("voice_score", 0.88f)
    set(value) = prefs.edit().putFloat("voice_score", value.coerceIn(0f, 1f)).apply()

  var strictPhraseLock: Boolean
    get() = prefs.getBoolean("strict_phrase_lock", false)
    set(value) = prefs.edit().putBoolean("strict_phrase_lock", value).apply()

  fun verify(): Pair<Boolean, String> {
    if (enrolledPhrase.length < 3) {
      return false to "আগে মালিকের ভয়েস ফ্রেজ এনরোল করুন।"
    }
    if (currentMatchScore < threshold) {
      return false to
        "অন্য কারও ভয়েস শনাক্ত হয়েছে (${"%.2f".format(currentMatchScore)} < $threshold)। অনুমোদিত মালিক ছাড়া কাজ করবে না।"
    }
    return true to "মালিকের ভয়েস যাচাই সফল।"
  }

  fun verifySpokenInput(spokenText: String): Pair<Boolean, String> {
    val (baseOk, baseReason) = verify()
    if (!baseOk) return false to baseReason
    if (!strictPhraseLock) return true to baseReason

    val ownerTokens =
      enrolledPhrase
        .lowercase(Locale.ROOT)
        .split(Regex("[\\s,?.!।]+"))
        .filter { it.length >= 2 }
    if (ownerTokens.isEmpty()) return false to "মালিকের ভয়েস ফ্রেজ খালি।"

    val lowerSpoken = spokenText.lowercase(Locale.ROOT)
    val matched = ownerTokens.count { lowerSpoken.contains(it) }
    val ratio = matched.toFloat() / ownerTokens.size.toFloat()
    return if (ratio >= 0.5f) {
      true to "মালিকের ভয়েস ফ্রেজ যাচাই সফল (${(ratio * 100).toInt()}%)।"
    } else {
      false to
        "ভয়েস ভেরিফাই লক চালু আছে: কমান্ডের সাথে মালিকের ভয়েস ফ্রেজ ('$enrolledPhrase') মেলেনি।"
    }
  }
}

object ContactResolver {
  internal fun extractDirectPhoneDigits(rawTarget: String): String? {
    val digits = rawTarget.filterIndexed { i, c -> c.isDigit() || (c == '+' && i == 0) }
    return if (digits.count { it.isDigit() } >= 6) digits else null
  }

  internal fun cleanQueryName(rawTarget: String): String {
    return rawTarget
      .replace("আমার", "")
      .replace("কে", "")
      .replace("-এ", "")
      .replace("এ", "")
      .trim()
  }

  fun findPhoneNumber(context: Context, rawTarget: String): String? {
    extractDirectPhoneDigits(rawTarget)?.let { return it }

    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      return null
    }

    val queryName = cleanQueryName(rawTarget)
    if (queryName.isBlank()) return null

    val cursor =
      context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(
          ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
          ContactsContract.CommonDataKinds.Phone.NUMBER,
        ),
        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
        arrayOf("%$queryName%"),
        null,
      )
    cursor?.use {
      if (it.moveToFirst()) {
        val numIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        if (numIndex >= 0) {
          return it.getString(numIndex)?.replace(" ", "")?.trim()
        }
      }
    }
    return null
  }
}

class HandsFreeWakeListener(
  private val context: Context,
  private val onStateText: (String) -> Unit,
  private val onWakeCommand: (String) -> Unit,
) {
  private val handler = Handler(Looper.getMainLooper())
  private var recognizer: SpeechRecognizer? = null
  private var enabled = false
  private var awaitingCommand = false
  private var lastWokenRoleName = "Elena"

  private val wakeTokens =
    listOf(
      "hey elena",
      "elena",
      "হেই এলেনা",
      "এলেনা",
      "hey ethan",
      "ethan",
      "হেই ইথান",
      "ইথান",
      "হেই রিশা",
      "hey risha",
      "রিশা",
      "risha",
      "হেই রিহাদ",
      "hey rihad",
      "রিহাদ",
      "rihad",
    )

  fun setEnabled(active: Boolean) {
    enabled = active
    awaitingCommand = false
    handler.removeCallbacksAndMessages(null)
    if (!active) {
      destroy()
      onStateText("OFF — বন্ধ আছে। চালু করতে বড় বাটনে ট্যাপ করুন।")
      return
    }
    onStateText("ON — 'Hey Elena' বা 'Hey Ethan' বলুন...")
    startListening()
  }

  private fun startListening() {
    if (!enabled) return
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      onStateText("এই ফোনে SpeechRecognizer পাওয়া যায়নি।")
      return
    }
    destroy()
    val sr =
      SpeechRecognizer.createSpeechRecognizer(context).apply {
        setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
              if (!enabled) return
              onStateText(
                if (awaitingCommand) "কমান্ড বলুন..." else "ON — 'Hey Elena' বা 'Hey Ethan' বলার অপেক্ষায়..."
              )
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
              if (!enabled) return
              awaitingCommand = false
              scheduleRestart(1100L)
            }

            override fun onResults(results: Bundle?) {
              if (!enabled) return
              val spoken =
                results
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()
              if (spoken.isBlank()) {
                scheduleRestart(900L)
                return
              }
              val lower = spoken.lowercase(Locale.ROOT)
              val matched = wakeTokens.firstOrNull { lower.contains(it) }

              if (!awaitingCommand) {
                if (matched != null) {
                  lastWokenRoleName =
                    if (
                      matched.contains("ethan") ||
                        matched.contains("ইথান") ||
                        matched.contains("রিহাদ") ||
                        matched.contains("rihad")
                    ) {
                      "Ethan"
                    } else {
                      "Elena"
                    }
                  val rest = lower.substringAfter(matched).trim()
                  if (rest.length >= 2) {
                    onWakeCommand(spoken)
                    scheduleRestart(1400L)
                  } else {
                    awaitingCommand = true
                    onStateText("হ্যাঁ বলুন, কী করতে হবে?")
                    scheduleRestart(250L)
                  }
                } else {
                  scheduleRestart(800L)
                }
              } else {
                awaitingCommand = false
                onWakeCommand("$lastWokenRoleName $spoken")
                scheduleRestart(1400L)
              }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
          }
        )
      }
    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
      }
    recognizer = sr
    sr.startListening(intent)
  }

  private fun scheduleRestart(delayMs: Long) {
    handler.removeCallbacksAndMessages(null)
    if (enabled) handler.postDelayed({ startListening() }, delayMs)
  }

  private fun destroy() {
    runCatching { recognizer?.stopListening() }
    runCatching { recognizer?.destroy() }
    recognizer = null
  }
}

enum class CharacterRole(
  val banglaName: String,
  val isFemale: Boolean,
  val voiceGender: CharacterVoiceGender,
) {
  RISHA("Elena", true, CharacterVoiceGender.FEMALE),
  RIHAD("Ethan", false, CharacterVoiceGender.MALE);

  companion object {
    fun detectFromText(rawText: String, fallback: CharacterRole): CharacterRole {
      val lower = rawText.lowercase(Locale.ROOT)
      return when {
        lower.contains("ethan") ||
          lower.contains("ইথান") ||
          lower.contains("রিহাদ") ||
          lower.contains("rihad") -> RIHAD
        lower.contains("elena") ||
          lower.contains("এলেনা") ||
          lower.contains("রিশা") ||
          lower.contains("risha") -> RISHA
        else -> fallback
      }
    }

    fun hasWakeName(rawText: String): Boolean {
      val lower = rawText.lowercase(Locale.ROOT)
      return listOf("elena", "এলেনা", "ethan", "ইথান", "রিশা", "risha", "রিহাদ", "rihad")
        .any { lower.contains(it) }
    }
  }
}

enum class EmotionalMood(val label: String) {
  CALM("শান্ত সঙ্গী"),
  SULK("অভিমান ও খুনসুটি"),
  SOLITUDE("একান্ত মোড"),
}

data class MasterChatEntry(val tag: String, val sender: String, val message: String)
