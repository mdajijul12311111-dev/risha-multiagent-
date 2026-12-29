package com.example.multiagent.ui

/**
 * Pure Kotlin JSON and CSV exporter for Live Audit Console entries.
 * Neutralizes CSV formula injection (leading =, +, -, @, tab, CR) so exported spreadsheets are safe.
 */
object AuditExportFormatter {

  fun toJson(entries: List<AuditConsoleEntry>): String = buildString {
    append("[\n")
    entries.forEachIndexed { idx, entry ->
      append("  {\n")
      append("    \"riskLevel\": \"").append(escapeJson(entry.riskLevel.name)).append("\",\n")
      append("    \"gateStatus\": \"").append(escapeJson(entry.gateStatus.name)).append("\",\n")
      append("    \"category\": \"").append(escapeJson(entry.categoryLabel.orEmpty())).append("\",\n")
      append("    \"message\": \"").append(escapeJson(entry.rawText)).append("\"\n")
      append("  }")
      if (idx < entries.lastIndex) append(',')
      append('\n')
    }
    append(']')
  }

  fun toCsv(entries: List<AuditConsoleEntry>): String = buildString {
    appendLine("riskLevel,gateStatus,category,message")
    for (entry in entries) {
      append(csvField(entry.riskLevel.name))
      append(',')
      append(csvField(entry.gateStatus.name))
      append(',')
      append(csvField(entry.categoryLabel.orEmpty()))
      append(',')
      appendLine(csvField(entry.rawText))
    }
  }

  private fun csvField(raw: String): String {
    val safe =
      if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
        "'$raw"
      } else {
        raw
      }
    val escaped = safe.replace("\"", "\"\"")
    return "\"$escaped\""
  }

  private fun escapeJson(value: String): String = buildString(value.length) {
    for (ch in value) {
      when (ch) {
        '\\' -> append("\\\\")
        '"' -> append("\\\"")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> append(ch)
      }
    }
  }
}
