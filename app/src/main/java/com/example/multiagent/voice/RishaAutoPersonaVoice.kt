package com.example.multiagent.voice

import com.example.multiagent.rules.AdultContentGuard
import java.util.Locale

enum class PersonaId(
  val banglaTitle: String,
  val pitch: Float,
  val rate: Float,
) {
  VILLAIN("ভিলেন", pitch = 0.89f, rate = 0.94f),
  CUTE_ROMANTIC("কিউট রোমান্টিক", pitch = 1.09f, rate = 0.96f),
  CALM_STRATEGIST("শান্ত স্ট্র্যাটেজিস্ট", pitch = 0.97f, rate = 0.95f),
  ENERGETIC_SCOUT("এনার্জেটিক স্কাউট", pitch = 1.06f, rate = 1.06f),
}

data class PersonaVoiceConfig(
  val persona: PersonaId,
  val isFemaleVoice: Boolean,
  val useGeminiCloudVoice: Boolean,
)

object AutoPersonaSelector {
  /**
   * ইউজারের কথা বা কাজের ধরন অনুযায়ী অটোমেটিক পার্সোনা ও ভয়েস সেট করে।
   */
  fun autoSelect(
    commandOrContext: String,
    currentConfig: PersonaVoiceConfig,
    isBusyMode: Boolean = false,
  ): PersonaVoiceConfig {
    val lower = commandOrContext.lowercase(Locale.ROOT)

    val detectedPersona =
      when {
        listOf("ভিলেন", "villain", "হুমকি", "কড়া", "বকা", "দম", "খবরদার").any { it in lower } ->
          PersonaId.VILLAIN
        listOf("কিউট", "রোমান্টিক", "romantic", "cute", "মিষ্টি", "ভালোবাসা", "মন", "খুনসুটি").any {
          it in lower
        } -> PersonaId.CUTE_ROMANTIC
        isBusyMode ||
          listOf("ব্যস্ত", "busy", "পরিকল্পনা", "plan", "স্ট্র্যাটেজিস্ট", "লগ").any {
            it in lower
          } -> PersonaId.CALM_STRATEGIST
        listOf("দ্রুত", "ফাস্ট", "fast", "খেল", "মজা", "fun", "এনার্জেটিক", "scout").any {
          it in lower
        } -> PersonaId.ENERGETIC_SCOUT
        else -> currentConfig.persona
      }

    // কমান্ডে "ছেলে/বয়েজ" বা "মেয়ে/গার্লস" উল্লেখ থাকলে ভয়েস জেন্ডারও অটো বদলায়
    val detectedFemale =
      when {
        listOf("বয়েজ", "ছেলে", "boy", "male").any { it in lower } -> false
        listOf("গার্লস", "মেয়ে", "girl", "female").any { it in lower } -> true
        else -> currentConfig.isFemaleVoice
      }

    return currentConfig.copy(
      persona = detectedPersona,
      isFemaleVoice = detectedFemale,
    )
  }
}

object TuiAndBanterLineBuilder {
  /**
   * 'তুই' সম্বোধন ও বকা/খুনসুটি ভঙ্গিতে রিপ্লাই তৈরি করে (১৮+ কন্টেন্ট সম্পূর্ণ ব্লকড)।
   */
  fun buildTuBanterReply(
    persona: PersonaId,
    rawUserText: String,
    isRepeatedOrSlow: Boolean = false,
    isBlockedOrMissingWake: Boolean = false,
  ): String {
    if (AdultContentGuard.containsAdultOr18Plus(rawUserText)) {
      return AdultContentGuard.safeRefusalMessage()
    }

    if (isBlockedOrMissingWake) {
      return when (persona) {
        PersonaId.VILLAIN -> "এই! আমাকে 'রিশা' না ডেকে উল্টাপাল্টা কী করছিস? ঠিকমতো ডাক!"
        PersonaId.CUTE_ROMANTIC -> "হেই, তুই তো আমাকে 'রিশা' বলে ডাকিসইনি! আগে ডাক, তারপর বলবো~"
        PersonaId.CALM_STRATEGIST -> "তুই 'রিশা' নামটি বলিসনি। আগে আমাকে ডাক, তারপর কাজ শুরু করি।"
        PersonaId.ENERGETIC_SCOUT -> "আরে ধুর! 'রিশা' না ডাকলে আমি রেডি হবো কীভাবে? ডাক তো আগে!"
      }
    }

    if (isRepeatedOrSlow) {
      return when (persona) {
        PersonaId.VILLAIN -> "কী রে, একই কথা বারবার বলছিস কেন? মাথা ঠিক আছে তোর?"
        PersonaId.CUTE_ROMANTIC ->
          "উফ তুই না, বারবার একই কথা বলে বকবক করছিস! আরেকটু পরিষ্কার করে বল না।"
        PersonaId.CALM_STRATEGIST ->
          "তুই একই নির্দেশ বারবার দিচ্ছিস। ধীর হ, কী করতে হবে তা স্পষ্ট করে বল।"
        PersonaId.ENERGETIC_SCOUT ->
          "এই যে পাগলা, বারবার একই জিনিস বলিস না তো! সরাসরি বল কী করবি!"
      }
    }

    return when (persona) {
      PersonaId.VILLAIN ->
        "হুম, তুই বলছিস '$rawUserText'? ঠিক আছে, আমি দেখছি—তবে ভুল করলে ছাড় পাবি না!"
      PersonaId.CUTE_ROMANTIC ->
        "আচ্ছা, তুই '$rawUserText' বলেছিস? ঠিক আছে, তোর জন্য আমি করে দিচ্ছি~"
      PersonaId.CALM_STRATEGIST ->
        "ঠিক আছে, তুই '$rawUserText' চেয়েছিস। আমি ধাপে ধাপে কাজটি গুছিয়ে নিচ্ছি।"
      PersonaId.ENERGETIC_SCOUT ->
        "চমৎকার! তুই '$rawUserText' বলেছিস, চল এক্ষুনি ঝটপট শুরু করি!"
    }
  }
}
