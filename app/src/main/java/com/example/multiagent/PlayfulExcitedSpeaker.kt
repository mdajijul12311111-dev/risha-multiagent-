package com.example.multiagent

import android.content.Context

/**
 * Playful, high-energy voice coach for key UX events (API key verification,
 * missing accessibility permission, wrong option feedback, and kill switch alerts).
 * Can either share an existing [TtsPersonaManager] or be constructed directly with a [Context].
 */
class PlayfulExcitedSpeaker private constructor(
  private val ttsManager: TtsPersonaManager,
  private val ownsManager: Boolean,
) {

  constructor(ttsManager: TtsPersonaManager) : this(ttsManager, ownsManager = false)

  constructor(context: Context) : this(TtsPersonaManager(context), ownsManager = true)

  private fun greetingPrefix(userName: String): String {
    val displayUserName = userName.trim()
    return if (displayUserName.isNotEmpty()) "$displayUserName, " else ""
  }

  fun speakExcited(message: String) {
    ttsManager.speakExcited(message)
  }

  fun onWrongOption(optionName: String, userName: String = "") {
    val prefix = greetingPrefix(userName)
    speakExcited("${prefix}ইশ! $optionName অপশনে একটু ভুল হয়ে গেছে! একদম চিন্তা নেই, আবার চেষ্টা করো তো!")
  }

  fun onApiKeySuccessThenPermissions(userName: String = "") {
    val prefix = greetingPrefix(userName)
    speakExcited(
      "${prefix}ইয়েস! আমি $AGENT_NAME! API Key ঠিক আছে, এবার ঝটপট Accessibility আর মাইক্রোফোন পারমিশন Allow করে দাও!"
    )
  }

  fun onPermissionNeeded(permissionLabel: String, userName: String = "") {
    val prefix = greetingPrefix(userName)
    speakExcited(
      "${prefix}আরে! আগে $permissionLabel পারমিশন Allow করতে হবে, নইলে কাজ করবে না! চলো Allow করে ফেলি!"
    )
  }

  fun onKillSwitchPressed(userName: String = "") {
    val prefix = greetingPrefix(userName)
    speakExcited("${prefix}ওহো! আমি $AGENT_NAME—কিল সুইচ চালু হয়েছে, সব কাজ এক্ষুনি থেমে গেছে!")
  }

  fun shutdown() {
    if (ownsManager) {
      ttsManager.release()
    } else {
      ttsManager.stop()
    }
  }
}
