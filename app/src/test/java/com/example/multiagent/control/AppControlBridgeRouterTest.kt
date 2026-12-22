package com.example.multiagent.control

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppControlBridgeRouterTest {

  @Test
  fun classifiesAllFourBridgesAndBlocksFinancialApps() {
    val bkash = AppControlBridgeRouter.classify("বিকাশে টাকা পাঠাও")
    assertEquals(AppControlBridge.ACCESSIBILITY_SERVICE, bkash.bridge)
    assertTrue(bkash.isFinancialSafetyBlocked)

    val yt = AppControlBridgeRouter.classify("ইউটিউবে গান চালাও")
    assertEquals(AppControlBridge.APP_INTENT_DEEP_LINK, yt.bridge)
    assertFalse(yt.isFinancialSafetyBlocked)

    val cam = AppControlBridgeRouter.classify("ক্যামেরা খোলো")
    assertEquals(AppControlBridge.APP_INTENT_DEEP_LINK, cam.bridge)

    val cal = AppControlBridgeRouter.classify("ক্যালেন্ডারে মিটিং সেট করো")
    assertEquals(AppControlBridge.APP_INTENT_DEEP_LINK, cal.bridge)

    val spotify = AppControlBridgeRouter.classify("Spotify প্লেলিস্ট পরিবর্তন করো")
    assertEquals(AppControlBridge.THIRD_PARTY_API, spotify.bridge)

    val pc = AppControlBridgeRouter.classify("Windows PC শাটডাউন করো")
    assertEquals(AppControlBridge.OS_AUTOMATION_BRIDGE, pc.bridge)
  }
}
