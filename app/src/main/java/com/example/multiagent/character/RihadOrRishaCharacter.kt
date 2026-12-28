package com.example.multiagent.character

import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

enum class CharacterIdentity(
  val banglaName: String,
  val englishName: String,
  val gender: VoiceGender,
) {
  RISHA(
    banglaName = "Elena",
    englishName = "Elena",
    gender = VoiceGender.FEMALE,
  ),
  RIHAD(
    banglaName = "Ethan",
    englishName = "Ethan",
    gender = VoiceGender.MALE,
  );

  companion object {
    fun fromGender(gender: VoiceGender): CharacterIdentity {
      return if (gender == VoiceGender.MALE) RIHAD else RISHA
    }
  }
}

object RihadRishaWakeMatcher {
  private val rishaAliases = listOf(
    "hey elena",
    "hi elena",
    "elena-কে",
    "elena",
    "এলেনাকে",
    "এলেনা",
    "hey risha",
    "hi risha",
    "risha",
    "রিশাকে",
    "রিশা",
  )
  private val rihadAliases = listOf(
    "hey ethan",
    "hi ethan",
    "ethan-কে",
    "ethan",
    "ইথানকে",
    "ইথান",
    "hey rihad",
    "hi rihad",
    "rihad",
    "রিহাদকে",
    "রিহাদ",
  )

  fun detectCalledIdentity(rawText: String): CharacterIdentity? {
    val lower = rawText.trim().lowercase()
    if (lower.isEmpty()) return null
    return when {
      rihadAliases.any { lower.contains(it.lowercase()) } -> CharacterIdentity.RIHAD
      rishaAliases.any { lower.contains(it.lowercase()) } -> CharacterIdentity.RISHA
      else -> null
    }
  }

  fun isCallingEither(rawText: String): Boolean = detectCalledIdentity(rawText) != null

  fun stripCharacterName(rawText: String): String {
    var cleaned = rawText.trim()
    val sortedAliases = (rishaAliases + rihadAliases).sortedByDescending { it.length }
    for (alias in sortedAliases) {
      cleaned = cleaned.replace(alias, "", ignoreCase = true).trim()
    }
    return cleaned.removePrefix(",").removePrefix("।").trim()
  }
}

@Composable
fun RihadOrRishaStage(
  gender: VoiceGender,
  activity: CharacterActivity,
  tier: RenderTier,
  isSpeaking: Boolean,
  modifier: Modifier = Modifier,
  @RawRes femaleVideoResId: Int = 0,
  @RawRes maleVideoResId: Int = 0,
) {
  RihadRishaVideoStage(
    gender = gender,
    activity = activity,
    tier = tier,
    isSpeaking = isSpeaking,
    femaleVideoResId = femaleVideoResId,
    maleVideoResId = maleVideoResId,
    modifier = modifier,
  )
}
