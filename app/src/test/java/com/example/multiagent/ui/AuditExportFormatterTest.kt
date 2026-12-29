package com.example.multiagent.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditExportFormatterTest {

  private val sampleEntries =
    listOf(
      AuditConsoleEntry(
        rawText = "[VOICE_LOCK] \"কল\" \\ ব্লক\nলাইন ২",
        riskLevel = AuditRiskLevel.HIGH_RISK,
        gateStatus = SecurityGateStatus.LOCKED_VOICE_GATE,
        categoryLabel = "Voice Lock",
      ),
      AuditConsoleEntry(
        rawText = "=SUM(A1:A2)",
        riskLevel = AuditRiskLevel.MEDIUM_RISK,
        gateStatus = SecurityGateStatus.AWAITING_CONFIRM,
        categoryLabel = "+formula",
      ),
      AuditConsoleEntry(
        rawText = "@cmd|calc",
        riskLevel = AuditRiskLevel.HIGH_RISK,
        gateStatus = SecurityGateStatus.BLOCKED,
        categoryLabel = "-risk",
      ),
    )

  @Test
  fun toJson_escapesQuotesBackslashesAndNewlines() {
    val json = AuditExportFormatter.toJson(sampleEntries)
    assertTrue(json.startsWith("["))
    assertTrue(json.endsWith("]"))
    assertTrue(json.contains("\"riskLevel\": \"HIGH_RISK\""))
    assertTrue(json.contains("\"gateStatus\": \"LOCKED_VOICE_GATE\""))
    assertTrue(json.contains("\\\"কল\\\" \\\\ ব্লক\\nলাইন ২"))
  }

  @Test
  fun toCsv_quotesFieldsAndNeutralizesFormulaInjection() {
    val csv = AuditExportFormatter.toCsv(sampleEntries)
    val lines = csv.trim().lines()
    assertTrue(lines.first() == "riskLevel,gateStatus,category,message")
    assertTrue(csv.contains("\"'=SUM(A1:A2)\""))
    assertTrue(csv.contains("\"'+formula\""))
    assertTrue(csv.contains("\"'@cmd|calc\""))
    assertTrue(csv.contains("\"'-risk\""))
    assertFalse(csv.contains("\"=SUM(A1:A2)\""))
    assertTrue(csv.contains("\"\"কল\"\""))
  }
}
