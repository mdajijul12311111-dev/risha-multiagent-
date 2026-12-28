package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ServerSessionGuardTest {

  @Test
  fun evaluateTurn_handlesTimeoutTooLongTrimAndOk() {
    val guard =
      ServerSessionGuard(
        TurnBounds(
          maxInputChars = 10,
          maxOutputChars = 5,
          maxContextMessages = 2,
          requestTimeoutMs = 1_000L,
        )
      )

    val timeout = guard.evaluateTurn("hi", listOf("a"), 1_500L)
    assertEquals(TurnStatus.TIMED_OUT, timeout.status)
    assertEquals(emptyList<String>(), timeout.keptMessages)
    assertNotNull(timeout.reasonBn)

    val tooLong = guard.evaluateTurn("12345678901", listOf("a"), 500L)
    assertEquals(TurnStatus.REJECTED_TOO_LONG, tooLong.status)
    assertEquals(emptyList<String>(), tooLong.keptMessages)
    assertNotNull(tooLong.reasonBn)

    val trimmed = guard.evaluateTurn("hi", listOf("m1", "m2", "m3"), 500L)
    assertEquals(TurnStatus.TRIMMED_CONTEXT, trimmed.status)
    assertEquals(listOf("m2", "m3"), trimmed.keptMessages)
    assertNull(trimmed.reasonBn)

    val ok = guard.evaluateTurn("hi", listOf("m1", "m2"), 500L)
    assertEquals(TurnStatus.OK, ok.status)
    assertEquals(listOf("m1", "m2"), ok.keptMessages)
    assertNull(ok.reasonBn)
  }

  @Test
  fun clampOutput_truncatesWithEllipsisWhenOverLimit() {
    val guard =
      ServerSessionGuard(
        TurnBounds(maxInputChars = 100, maxOutputChars = 5, maxContextMessages = 4, requestTimeoutMs = 5_000L)
      )
    assertEquals("hello", guard.clampOutput("hello"))
    assertEquals("hello…", guard.clampOutput("hello world"))
  }
}
