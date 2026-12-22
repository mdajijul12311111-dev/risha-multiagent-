package com.example.multiagent.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionCapabilityGateTest {

  @Test
  fun classifyAndGuard_blocksDesktopFileTasksWithoutBridge() {
    val result = VisionCapabilityGate.classifyAndGuard("আমার PDF ফাইল সাজাও")
    assertTrue(result is VisionPolicyResult.UnsupportedOnCurrentPlatform)

    val bridged =
      VisionCapabilityGate.classifyAndGuard("word ফাইল পড়ো", isDesktopBridgeConnected = true)
    assertTrue(bridged is VisionPolicyResult.AllowedLocalOrAction)
  }

  @Test
  fun classifyAndGuard_requiresDraftConfirmationForCommunication() {
    val msg = VisionCapabilityGate.classifyAndGuard("রহিমকে মেসেজ পাঠাও")
    assertTrue(msg is VisionPolicyResult.NeedsDraftConfirmation)
    assertEquals(
      VisionDomain.COMMUNICATION,
      (msg as VisionPolicyResult.NeedsDraftConfirmation).domain,
    )

    val email = VisionCapabilityGate.classifyAndGuard("বসকে ইমেইল লেখো")
    assertTrue(email is VisionPolicyResult.NeedsDraftConfirmation)
  }

  @Test
  fun classifyAndGuard_classifiesRoutineMediaSystemAndVoiceChat() {
    val routine = VisionCapabilityGate.classifyAndGuard("সকাল ৭টায় অ্যালার্ম দাও")
    assertEquals(
      VisionDomain.PRODUCTIVITY_ROUTINE,
      (routine as VisionPolicyResult.AllowedLocalOrAction).domain,
    )

    val media = VisionCapabilityGate.classifyAndGuard("ভলিউম বাড়াও")
    assertEquals(VisionDomain.WEB_MEDIA, (media as VisionPolicyResult.AllowedLocalOrAction).domain)

    val sys = VisionCapabilityGate.classifyAndGuard("সেটিংস খোলো")
    assertEquals(
      VisionDomain.SYSTEM_APP_CONTROL,
      (sys as VisionPolicyResult.AllowedLocalOrAction).domain,
    )

    val chat = VisionCapabilityGate.classifyAndGuard("আজকে কেমন আছো")
    assertEquals(VisionDomain.VOICE_CHAT, (chat as VisionPolicyResult.AllowedLocalOrAction).domain)
  }
}
