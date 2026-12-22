package com.example.multiagent.today

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayRishaSpecTest {

  @Test
  fun todaySpec_containsFiveFeaturesAcrossAllModes() {
    val features = TodayRishaSpec.features
    assertEquals(5, features.size)
    assertTrue(
      features.all { it.titleBn.isNotBlank() && it.groupBn.isNotBlank() && it.noteBn.isNotBlank() }
    )
    assertEquals(2, features.count { it.mode == TodayCapabilityMode.READY_DIRECT })
    assertEquals(1, features.count { it.mode == TodayCapabilityMode.CONFIRM_REQUIRED })
    assertEquals(1, features.count { it.mode == TodayCapabilityMode.NOT_ALWAYS_ON })
    assertEquals(1, features.count { it.mode == TodayCapabilityMode.NEEDS_BRIDGE_OR_API })
  }
}
