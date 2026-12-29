package com.example.multiagent.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonaSettingsValidatorTest {

  @Test
  fun validateProxyUrl_acceptsBlankAndValidHttpsAndRejectsUnsafeInputs() {
    assertNull(PersonaSettingsValidator.validateProxyUrl(""))
    assertNull(PersonaSettingsValidator.validateProxyUrl("   "))
    assertNull(PersonaSettingsValidator.validateProxyUrl("https://api.example.com/tts"))
    assertNull(PersonaSettingsValidator.validateProxyUrl("https://localhost:8443/speak"))

    assertNotNull(PersonaSettingsValidator.validateProxyUrl("http://api.example.com/tts"))
    assertNotNull(PersonaSettingsValidator.validateProxyUrl("https://api.example.com/my path"))
    assertNotNull(PersonaSettingsValidator.validateProxyUrl("https://user:pass@api.example.com/tts"))
    assertNotNull(PersonaSettingsValidator.validateProxyUrl("https://invalidhost/tts"))
    assertNotNull(PersonaSettingsValidator.validateProxyUrl("ftp://api.example.com/tts"))
  }

  @Test
  fun validateTimeouts_enforcesSafeOperationalBounds() {
    assertNull(PersonaSettingsValidator.validateTimeouts(6, 180, 600))
    assertNotNull(PersonaSettingsValidator.validateTimeouts(2, 180, 600))
    assertNotNull(PersonaSettingsValidator.validateTimeouts(31, 180, 600))
    assertNotNull(PersonaSettingsValidator.validateTimeouts(6, 15, 600))
    assertNotNull(PersonaSettingsValidator.validateTimeouts(6, 601, 600))
    assertNotNull(PersonaSettingsValidator.validateTimeouts(6, 180, 59))
    assertNotNull(PersonaSettingsValidator.validateTimeouts(6, 180, 1801))
  }

  @Test
  fun validateThresholds_enforcesRangeGapAndFiniteValues() {
    assertNull(PersonaSettingsValidator.validateThresholds(0.68f, 0.85f))
    assertNotNull(PersonaSettingsValidator.validateThresholds(0.49f, 0.85f))
    assertNotNull(PersonaSettingsValidator.validateThresholds(0.68f, 0.99f))
    assertNotNull(PersonaSettingsValidator.validateThresholds(0.84f, 0.85f))
    assertNotNull(PersonaSettingsValidator.validateThresholds(Float.NaN, 0.85f))
    assertNotNull(PersonaSettingsValidator.validateThresholds(0.68f, Float.POSITIVE_INFINITY))
  }

  @Test
  fun defaults_alwaysPassesValidation() {
    val result = PersonaSettingsValidator.validate(PersonaSettingsValidator.defaults())
    assertTrue(result.isValid)
    assertEquals(null, result.proxyUrlError)
    assertEquals(null, result.timeoutError)
    assertEquals(null, result.thresholdError)

    val invalid =
      PersonaSettingsValidator.defaults().copy(ttsProxyUrl = "http://insecure.example.com")
    assertFalse(PersonaSettingsValidator.validate(invalid).isValid)
  }
}
