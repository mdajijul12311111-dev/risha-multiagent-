package com.example.multiagent.step1

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemUtilityActionsTest {

  @Test
  fun parseRequest_parsesVolumeWifiSearchAndAlarm() {
    assertEquals(
      SystemUtilityRequest.AdjustVolume(increase = true),
      SystemUtilityActions.parseRequest("ভলিউম বাড়াও"),
    )
    assertEquals(
      SystemUtilityRequest.AdjustVolume(increase = false),
      SystemUtilityActions.parseRequest("volume down"),
    )
    assertEquals(
      SystemUtilityRequest.OpenInternetPanel,
      SystemUtilityActions.parseRequest("ওয়াই-ফাই প্যানেল খোলো"),
    )

    val yt = SystemUtilityActions.parseRequest("ইউটিউবে বাংলা গান খোঁজো")
    assertTrue(yt is SystemUtilityRequest.Search)
    assertEquals("বাংলা গান", (yt as SystemUtilityRequest.Search).query)
    assertTrue(yt.onYoutube)

    val web = SystemUtilityActions.parseRequest("গুগলে আবহাওয়া সার্চ করো")
    assertTrue(web is SystemUtilityRequest.Search)
    assertEquals("আবহাওয়া", (web as SystemUtilityRequest.Search).query)
    assertEquals(false, web.onYoutube)

    val alarm = SystemUtilityActions.parseRequest("রাত ৮:৩০ অ্যালার্ম দাও")
    assertEquals(
      SystemUtilityRequest.SetAlarm(hour = 20, minute = 30, label = "Risha Alarm"),
      alarm,
    )

    assertEquals(
      SystemUtilityRequest.OpenBluetoothSettings,
      SystemUtilityActions.parseRequest("ব্লুটুথ সেটিংস খোলো"),
    )
    assertEquals(
      SystemUtilityRequest.SetTimer(seconds = 600, label = "Risha Timer"),
      SystemUtilityActions.parseRequest("১০ মিনিটের টাইমার দাও"),
    )
    assertEquals(
      SystemUtilityRequest.SetTimer(seconds = 45, label = "Risha Timer"),
      SystemUtilityActions.parseRequest("45 sec timer"),
    )
    assertEquals(
      SystemUtilityRequest.ToggleTorch(enabled = true),
      SystemUtilityActions.parseRequest("টর্চলাইট চালু করো"),
    )
    assertEquals(
      SystemUtilityRequest.ToggleTorch(enabled = false),
      SystemUtilityActions.parseRequest("torch off"),
    )
    assertEquals(
      SystemUtilityRequest.OpenMaps(query = "ঢাকা"),
      SystemUtilityActions.parseRequest("ম্যাপে ঢাকা দেখাও"),
    )
    assertEquals(
      SystemUtilityRequest.OpenDisplaySettings,
      SystemUtilityActions.parseRequest("ব্রাইটনেস কমাও"),
    )
    assertEquals(
      SystemUtilityRequest.OpenDisplaySettings,
      SystemUtilityActions.parseRequest("display settings"),
    )
    assertEquals(
      SystemUtilityRequest.OpenCamera,
      SystemUtilityActions.parseRequest("ক্যামেরা খোলো"),
    )
    val cal = SystemUtilityActions.parseRequest("ক্যালেন্ডারে মিটিং সেট করো")
    assertTrue(cal is SystemUtilityRequest.OpenCalendarDraft)
    assertEquals(
      SystemUtilityRequest.OpenGallery,
      SystemUtilityActions.parseRequest("গ্যালারি খোলো"),
    )
    assertEquals(
      SystemUtilityRequest.OpenDndSettings,
      SystemUtilityActions.parseRequest("ডু নট ডিস্টার্ব সেটিংস"),
    )
    assertTrue(SystemUtilityActions.parseRequest("জিমেইল খোলো") is SystemUtilityRequest.OpenGmailDraft)

    assertNull(SystemUtilityActions.parseRequest("কেমন আছো"))
  }

  @Test
  fun normalizeBanglaDigits_convertsAllBanglaNumerals() {
    assertEquals("0123456789", SystemUtilityActions.normalizeBanglaDigits("০১২৩৪৫৬৭৮৯"))
  }
}
