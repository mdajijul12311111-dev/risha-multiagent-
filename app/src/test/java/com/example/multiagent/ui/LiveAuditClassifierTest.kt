package com.example.multiagent.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveAuditClassifierTest {

  @Test
  fun classify_detectsKillSwitchAsHighRiskKilled() {
    val entry = LiveAuditClassifier.classify("Kill Switch: সব অ্যাকশন ও লিসেনিং সাথে সাথে বন্ধ।")
    assertEquals(AuditRiskLevel.HIGH_RISK, entry.riskLevel)
    assertEquals(SecurityGateStatus.KILL_SWITCH, entry.gateStatus)
    assertEquals("Kill Switch", entry.categoryLabel)
  }

  @Test
  fun classify_detectsVoiceLockAndKeyRotationEvents() {
    val lockEntry =
      LiveAuditClassifier.classify("[VOICE_LOCK] নিরাপত্তা: কল ডায়াল (Outbound Call) সম্পন্ন করতে Voice Lock যাচাই করুন।")
    assertEquals(AuditRiskLevel.HIGH_RISK, lockEntry.riskLevel)
    assertEquals(SecurityGateStatus.LOCKED_VOICE_GATE, lockEntry.gateStatus)

    val rotateEntry =
      LiveAuditClassifier.classify("অন্য ডিভাইসের এনক্রিপশন কী শনাক্ত হয়েছে — Key Rotation প্রয়োজন।")
    assertEquals(AuditRiskLevel.HIGH_RISK, rotateEntry.riskLevel)
    assertEquals(SecurityGateStatus.LOCKED_VOICE_GATE, rotateEntry.gateStatus)
    assertEquals("Key Rotation", rotateEntry.categoryLabel)
  }

  @Test
  fun classify_detectsBlockedAndConfirmationCommands() {
    val blocked = LiveAuditClassifier.classify("[BLOCK] গার্ড: কম ট্রাস্ট স্কোরের কারণে ব্লক করা হয়েছে।")
    assertEquals(AuditRiskLevel.HIGH_RISK, blocked.riskLevel)
    assertEquals(SecurityGateStatus.BLOCKED, blocked.gateStatus)

    val confirm = LiveAuditClassifier.classify("ইমেইল ড্রাফট মোড চালু — পাঠানোর আগে Confirm আবশ্যক।")
    assertEquals(AuditRiskLevel.HIGH_RISK, confirm.riskLevel)
    assertEquals(SecurityGateStatus.AWAITING_CONFIRM, confirm.gateStatus)
    assertEquals("Email Draft", confirm.categoryLabel)
  }

  @Test
  fun classify_detectsAllowedHighRiskAndNormalInfoLogs() {
    val allowedCall = LiveAuditClassifier.classify("[CALL] Elena: 01700000000 নম্বরে কল ডায়াল খুলে দিয়েছি।")
    assertEquals(AuditRiskLevel.HIGH_RISK, allowedCall.riskLevel)
    assertEquals(SecurityGateStatus.ALLOWED, allowedCall.gateStatus)
    assertEquals("Call", allowedCall.categoryLabel)

    val normal = LiveAuditClassifier.classify("উত্তর: আজকের আবহাওয়া বেশ ভালো।")
    assertEquals(AuditRiskLevel.NORMAL, normal.riskLevel)
    assertEquals(SecurityGateStatus.INFO, normal.gateStatus)
  }

  @Test
  fun summarizeAndFilter_workAccurately() {
    val entries =
      listOf(
        LiveAuditClassifier.classify("Kill Switch চালু"),
        LiveAuditClassifier.classify("[VOICE_LOCK] নিরাপত্তা: Voice Lock যাচাই করুন"),
        LiveAuditClassifier.classify("[CONFIRM] গার্ড: অনুমোদন দিন"),
        LiveAuditClassifier.classify("উত্তর: হ্যালো!"),
      )

    val summary = LiveAuditClassifier.summarize(entries)
    assertEquals(4, summary.total)
    assertEquals(2, summary.highRiskCount)
    assertEquals(2, summary.blockedOrLockedCount)
    assertEquals(1, summary.awaitingConfirmCount)

    assertEquals(2, LiveAuditClassifier.filter(entries, AuditConsoleFilter.HIGH_RISK).size)
    assertEquals(3, LiveAuditClassifier.filter(entries, AuditConsoleFilter.GATE_EVENTS).size)
    assertTrue(LiveAuditClassifier.filter(entries, AuditConsoleFilter.ALL).size == 4)
  }
}
