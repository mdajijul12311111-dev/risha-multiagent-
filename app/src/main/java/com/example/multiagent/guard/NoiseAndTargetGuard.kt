package com.example.multiagent.guard

import com.example.multiagent.step1.Step1Command
import com.example.multiagent.step1.Step1Intent

sealed class CommandSafetyVerdict {
  data class SafeToRun(val command: Step1Command) : CommandSafetyVerdict()

  data class NeedsConfirmation(val command: Step1Command, val summaryBn: String) :
    CommandSafetyVerdict()

  data class RejectedNoiseOrIncomplete(val reasonBn: String) : CommandSafetyVerdict()

  data class KilledImmediately(
    val messageBn: String = "Kill Switch চালু — সব কাজ সাথে সাথে বন্ধ।"
  ) : CommandSafetyVerdict()
}

object NoiseAndTargetGuard {

  fun verify(
    command: Step1Command,
    confidenceScore: Float? = null,
    isSystemKilled: Boolean = false,
  ): CommandSafetyVerdict {
    if (command.intent == Step1Intent.KILL_SWITCH) {
      return CommandSafetyVerdict.KilledImmediately()
    }

    if (isSystemKilled && command.intent != Step1Intent.RESUME) {
      return CommandSafetyVerdict.RejectedNoiseOrIncomplete(
        "সিস্টেম এখন Stopped অবস্থায় আছে; আগে Listen/Start দিয়ে সক্রিয় করুন।"
      )
    }

    // কম আস্থার অস্পষ্ট ট্রান্সক্রিপ্ট হলে অকার্যকর কমান্ড ব্লক
    if (confidenceScore != null && confidenceScore in 0.0f..0.28f) {
      return CommandSafetyVerdict.RejectedNoiseOrIncomplete(
        "কোলাহল বা অস্পষ্ট শব্দের কারণে কমান্ডটি ধরা যায়নি; আবার স্পষ্ট করে বলুন।"
      )
    }

    return when (command.intent) {
      Step1Intent.OPEN_APP -> {
        if (command.target.isBlank() || command.target.length < 2) {
          CommandSafetyVerdict.RejectedNoiseOrIncomplete(
            "কোন অ্যাপ খুলবেন তা স্পষ্ট নয়; যেমন বলুন—\"YouTube খোলো\"।"
          )
        } else {
          CommandSafetyVerdict.SafeToRun(command)
        }
      }

      Step1Intent.CLICK_TARGET -> {
        if (command.target.isBlank() || command.target.length < 2) {
          CommandSafetyVerdict.RejectedNoiseOrIncomplete(
            "কোন বাটন বা অপশনে চাপবেন তা স্পষ্ট নয়; আবার বলুন।"
          )
        } else {
          CommandSafetyVerdict.SafeToRun(command)
        }
      }

      Step1Intent.TYPE_TEXT -> {
        if (command.value.isBlank()) {
          CommandSafetyVerdict.RejectedNoiseOrIncomplete("কী লিখবেন তা বোঝা যায়নি; স্পষ্ট শব্দ বলুন।")
        } else {
          CommandSafetyVerdict.SafeToRun(command)
        }
      }

      Step1Intent.SCROLL_DOWN,
      Step1Intent.SCROLL_UP,
      Step1Intent.BACK,
      Step1Intent.HOME,
      Step1Intent.RESUME -> CommandSafetyVerdict.SafeToRun(command)

      Step1Intent.UNKNOWN ->
        CommandSafetyVerdict.RejectedNoiseOrIncomplete(
          "অস্পষ্ট বা অচেনা কথা ধরা পড়েছে; ছোট কমান্ড বলুন বা Listen বন্ধ রাখুন।"
        )

      Step1Intent.KILL_SWITCH -> CommandSafetyVerdict.KilledImmediately()
    }
  }

  fun wrapRiskyCallOrMessage(
    isCall: Boolean,
    recipient: String,
    messageBody: String = "",
  ): CommandSafetyVerdict {
    val cleanRecipient = recipient.trim()
    if (cleanRecipient.length < 2) {
      return CommandSafetyVerdict.RejectedNoiseOrIncomplete(
        "কার নম্বরে বা কার কাছে পাঠাবেন তা স্পষ্ট নয়; আবার বলুন।"
      )
    }
    val summary =
      if (isCall) {
        "$cleanRecipient-কে কল করা হবে। এটি কি নিশ্চিত করবেন? Confirm বা Cancel চাপুন।"
      } else {
        "$cleanRecipient-এর কাছে মেসেজ (\"$messageBody\") পাঠানো হবে। নিশ্চিত করতে Confirm চাপুন।"
      }
    return CommandSafetyVerdict.NeedsConfirmation(
      command =
        Step1Command(
          intent = if (isCall) Step1Intent.CLICK_TARGET else Step1Intent.TYPE_TEXT,
          target = cleanRecipient,
          value = messageBody,
          raw = summary,
        ),
      summaryBn = summary,
    )
  }
}
