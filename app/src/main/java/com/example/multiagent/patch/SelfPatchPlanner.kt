package com.example.multiagent.patch

enum class PatchTarget {
  RUNTIME_CONFIG, // নিরাপদ: থিম, টকটাইম, ভয়েস মুড
  CODE_PROPOSAL, // নিয়ন্ত্রিত: শুধু রিভিউ/CI-এর জন্য ড্রাফট
}

data class PatchProposal(
  val id: String,
  val target: PatchTarget,
  val summaryBn: String,
  val payload: String,
  val requiresHumanApproval: Boolean = true,
)

class SelfPatchPlanner {
  private val elenaTerms = listOf("এলেনা", "elena", "রিসা", "রিশা", "risha")
  private val ethanTerms = listOf("ইথান", "ethan", "রিহাদ", "rihad")

  fun planFromCommand(commandText: String, commandId: String): PatchProposal {
    val trimmed = commandText.trim()
    val text = trimmed.lowercase()

    // ১. নিরাপদ রানটাইম কনফিগ বদল (Elena / Ethan প্রোফাইল ও অরব কালার গ্রেডিং)
    if (elenaTerms.any { text.contains(it) }) {
      return PatchProposal(
        id = commandId,
        target = PatchTarget.RUNTIME_CONFIG,
        summaryBn = "ডিফল্ট প্রোফাইল Elena-তে বদলানোর কনফিগ প্যাচ",
        payload = """{"activePersona":"ELENA","orbTint":"VIOLET_GOLD"}""",
        requiresHumanApproval = false,
      )
    }

    if (ethanTerms.any { text.contains(it) }) {
      return PatchProposal(
        id = commandId,
        target = PatchTarget.RUNTIME_CONFIG,
        summaryBn = "ডিফল্ট প্রোফাইল Ethan-এ বদলানোর কনফিগ প্যাচ",
        payload = """{"activePersona":"ETHAN","orbTint":"CYAN_BLUE"}""",
        requiresHumanApproval = false,
      )
    }

    // ২. কোড পরিবর্তনের অনুরোধ -> সরাসরি রান নয়, শুধু রিভিউ ড্রাফট (Play Policy নিরাপদ)
    val singleLinePrompt = trimmed.replace(Regex("[\\r\\n]+"), " ")
    return PatchProposal(
      id = commandId,
      target = PatchTarget.CODE_PROPOSAL,
      summaryBn = "কোড পরিবর্তনের প্রস্তাব (সরাসরি অ্যাপে প্রয়োগ হবে না)",
      payload = "// TODO: Review in Git/CI before build\n// Prompt: $singleLinePrompt",
      requiresHumanApproval = true,
    )
  }
}
