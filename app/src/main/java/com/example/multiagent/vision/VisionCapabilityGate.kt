package com.example.multiagent.vision

import java.util.Locale

enum class VisionDomain {
  VOICE_CHAT,
  SYSTEM_APP_CONTROL,
  COMMUNICATION,
  PRODUCTIVITY_ROUTINE,
  WEB_MEDIA,
}

sealed class VisionPolicyResult {
  data class AllowedLocalOrAction(val domain: VisionDomain, val noteBn: String) :
    VisionPolicyResult()

  data class NeedsDraftConfirmation(val domain: VisionDomain, val promptBn: String) :
    VisionPolicyResult()

  data class UnsupportedOnCurrentPlatform(val reasonBn: String) : VisionPolicyResult()
}

object VisionCapabilityGate {
  fun classifyAndGuard(
    rawRequest: String,
    isDesktopBridgeConnected: Boolean = false,
  ): VisionPolicyResult {
    val text = rawRequest.trim().lowercase(Locale.ROOT)

    // পিসি/ফাইল ম্যানেজমেন্টের সীমাবদ্ধতা
    if (
      (text.contains("ফাইল") || text.contains("pdf") || text.contains("word")) &&
        !isDesktopBridgeConnected
    ) {
      return VisionPolicyResult.UnsupportedOnCurrentPlatform(
        "এই Android অ্যাপে সরাসরি PC ফাইল সাজানো বা Word/PDF বিশ্লেষণ নেই; এর জন্য আলাদা Desktop Bridge লাগবে।"
      )
    }

    // যোগাযোগে সরাসরি পাঠানোর বদলে ড্রাফট ও কনফার্মেশন
    if (
      text.contains("মেসেজ") ||
        text.contains("ইমেইল") ||
        text.contains("whatsapp") ||
        text.contains("slack")
    ) {
      return VisionPolicyResult.NeedsDraftConfirmation(
        domain = VisionDomain.COMMUNICATION,
        promptBn = "সরাসরি পাঠানো হবে না; আগে ড্রাফট তৈরি করে Confirm চাপুন।",
      )
    }

    return when {
      text.contains("রিমাইন্ডার") || text.contains("অ্যালার্ম") || text.contains("রুটিন") ->
        VisionPolicyResult.AllowedLocalOrAction(
          VisionDomain.PRODUCTIVITY_ROUTINE,
          "রুটিন/রিমাইন্ডার ফ্লো",
        )
      text.contains("গান") ||
        text.contains("youtube") ||
        text.contains("spotify") ||
        text.contains("ভলিউম") ->
        VisionPolicyResult.AllowedLocalOrAction(
          VisionDomain.WEB_MEDIA,
          "মিডিয়া/ব্রাউজিং কন্ট্রোল",
        )
      text.contains("খোলো") || text.contains("বন্ধ") || text.contains("স্ক্রিন") ->
        VisionPolicyResult.AllowedLocalOrAction(
          VisionDomain.SYSTEM_APP_CONTROL,
          "অ্যাপ/স্ক্রিন কন্ট্রোল",
        )
      else ->
        VisionPolicyResult.AllowedLocalOrAction(
          VisionDomain.VOICE_CHAT,
          "সংক্ষিপ্ত ভয়েস/চ্যাট উত্তর",
        )
    }
  }
}
