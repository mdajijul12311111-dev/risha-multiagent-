package com.example.multiagent.setup

import android.content.ContextWrapper
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.InputSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaSetupAndPermissionsTest {

  @Test
  fun ownerVoiceCheckerEnrollsAndVerifiesStrictOwnerThreshold() {
    val checker = OwnerVoiceChecker(matchThreshold = 0.80f)

    assertFalse(checker.isOwnerEnrolled())
    assertEquals(VoiceCheckVerdict.NOT_ENROLLED, checker.checkVoice(0.95f).verdict)

    assertFalse(checker.enrollOwnerVoiceSample("ab"))
    assertTrue(checker.enrollOwnerVoiceSample("sample_one"))
    assertFalse(checker.isOwnerEnrolled())
    assertTrue(checker.enrollOwnerVoiceSample("sample_two"))
    assertTrue(checker.isOwnerEnrolled())

    assertEquals(
      VoiceCheckVerdict.NOISY_OR_SHORT,
      checker.checkVoice(0.95f, isTooShortOrNoise = true).verdict,
    )
    assertEquals(VoiceCheckVerdict.OTHER_VOICE_BLOCKED, checker.checkVoice(0.65f).verdict)
    assertEquals(VoiceCheckVerdict.AUTHORIZED_OWNER, checker.checkVoice(0.85f).verdict)

    checker.resetOwnerVoice()
    assertFalse(checker.isOwnerEnrolled())
  }

  @Test
  fun permissionControllerSnapshotReflectsOptionToggles() {
    val fakeContext =
      object : ContextWrapper(null) {
        override fun getPackageName(): String = "com.example.multiagent"
      }
    val controller = RishaPermissionController(fakeContext)
    controller.messageOptionEnabled = true
    controller.notificationOptionEnabled = true
    controller.overviewOptionEnabled = false

    val snap = controller.getSnapshot()
    assertTrue(snap.messageOptionEnabled)
    assertTrue(snap.notificationOptionEnabled)
    assertFalse(snap.overviewOptionEnabled)
  }

  @Test
  fun strictVoiceGatedCommandRunnerBlocksUnsafeOrUnauthorizedInputs() {
    var now = 2_000L
    val guard = ActionGuard(clockMs = { now })
    val checker = OwnerVoiceChecker(matchThreshold = 0.80f)
    checker.enrollOwnerVoiceSample("voice_a")
    checker.enrollOwnerVoiceSample("voice_b")

    val runner = StrictVoiceGatedCommandRunner(guard, checker)

    val (untrustedOk, _) =
      runner.runIfOwnerVoiceVerified("open app", InputSource.EXTERNAL_UNTRUSTED, 0.95f)
    assertFalse(untrustedOk)

    val (adultOk, _) =
      runner.runIfOwnerVoiceVerified("18+ adult site", InputSource.USER_DIRECT, 0.95f)
    assertFalse(adultOk)

    val (otherVoiceOk, _) =
      runner.runIfOwnerVoiceVerified("রিশা, খোলো", InputSource.USER_DIRECT, 0.50f)
    assertFalse(otherVoiceOk)

    val (ok, msg) =
      runner.runIfOwnerVoiceVerified("রিশা, সেটিংস খোলো", InputSource.USER_DIRECT, 0.91f)
    assertTrue(ok)
    assertTrue(msg.contains("ভয়েস যাচাই"))

    guard.isKillSwitchEnabled = true
    val (killedOk, _) =
      runner.runIfOwnerVoiceVerified("রিশা, সেটিংস খোলো", InputSource.USER_DIRECT, 0.95f)
    assertFalse(killedOk)
  }
}
