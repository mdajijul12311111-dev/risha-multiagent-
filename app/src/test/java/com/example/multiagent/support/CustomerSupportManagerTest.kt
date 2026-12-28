package com.example.multiagent.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerSupportManagerTest {

  @Test
  fun isOrderIntent_detectsBanglaAndEnglishOrderRequests() {
    assertTrue(CustomerSupportManager.isOrderIntent("আমি একটি টি-শার্ট অর্ডার করতে চাই"))
    assertTrue(CustomerSupportManager.isOrderIntent("Please book this order"))
    assertFalse(CustomerSupportManager.isOrderIntent("আজকের আবহাওয়া কেমন?"))
  }

  @Test
  fun findAnswerInKb_matchesBestRelevantLine() {
    val kb =
      """
      টি-শার্ট দাম ৪৫০ টাকা এবং সাইজ M, L, XL পাওয়া যায়।
      ডেলিভারি চার্জ ঢাকার ভিতরে ৬০ টাকা, ঢাকার বাইরে ১২০ টাকা।
      """.trimIndent()

    val priceHit = CustomerSupportManager.findAnswerInKb("টি-শার্ট দাম কত?", kb)
    assertEquals("টি-শার্ট দাম ৪৫০ টাকা এবং সাইজ M, L, XL পাওয়া যায়।", priceHit)

    val deliveryHit = CustomerSupportManager.findAnswerInKb("ঢাকার বাইরে ডেলিভারি চার্জ", kb)
    assertEquals("ডেলিভারি চার্জ ঢাকার ভিতরে ৬০ টাকা, ঢাকার বাইরে ১২০ টাকা।", deliveryHit)

    assertNull(CustomerSupportManager.findAnswerInKb("ল্যাপটপ ওয়ারেন্টি", kb))
  }

  @Test
  fun formatOrderSummary_includesAllFields() {
    val text =
      CustomerSupportManager.formatOrderSummary(
        SupportOrderDraft(
          customerName = "আহমেদ",
          address = "ধানমন্ডি, ঢাকা",
          phone = "01700000000",
          itemDetails = "২টি টি-শার্ট",
        )
      )
    assertTrue(text.contains("Elena / Ethan Support"))
    assertTrue(text.contains("আহমেদ"))
    assertTrue(text.contains("01700000000"))
    assertTrue(text.contains("ধানমন্ডি, ঢাকা"))
    assertTrue(text.contains("২টি টি-শার্ট"))
  }
}
