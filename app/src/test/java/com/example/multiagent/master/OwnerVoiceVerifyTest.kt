package com.example.multiagent.master

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OwnerVoiceVerifyTest {

  @Test
  fun characterRole_detectsElenaAndEthanAndSetsGender() {
    val ethan = CharacterRole.detectFromText("Ethan, call Rahim", CharacterRole.RISHA)
    assertEquals(CharacterRole.RIHAD, ethan)
    assertEquals("Ethan", ethan.banglaName)
    assertFalse(ethan.isFemale)

    val elena = CharacterRole.detectFromText("এলেনা, গান চালাও", CharacterRole.RIHAD)
    assertEquals(CharacterRole.RISHA, elena)
    assertEquals("Elena", elena.banglaName)
    assertTrue(elena.isFemale)

    assertTrue(CharacterRole.hasWakeName("Hey Elena open YouTube"))
    assertTrue(CharacterRole.hasWakeName("ইথান সময় বলো"))
  }

  @Test
  fun ownerVoiceGuard_enforcesStrictPhraseLockWhenEnabled() {
    val ctx = RuntimeEnvironment.getApplication()
    val guard = OwnerVoiceGuard(ctx)
    guard.enrolledPhrase = "Elena আমি মালিক"
    guard.currentMatchScore = 0.90f
    guard.strictPhraseLock = true

    val (okMatch, _) = guard.verifySpokenInput("Elena আমি মালিক ইউটিউব খোলো")
    assertTrue(okMatch)

    val (okMismatch, _) = guard.verifySpokenInput("অন্য কেউ বলছে ফোন খোলো")
    assertFalse(okMismatch)

    guard.strictPhraseLock = false
    val (okUnlocked, _) = guard.verifySpokenInput("অন্য কেউ বলছে")
    assertTrue(okUnlocked)
  }
}
