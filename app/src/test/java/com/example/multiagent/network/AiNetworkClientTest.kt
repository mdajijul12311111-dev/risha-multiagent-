package com.example.multiagent.network

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiNetworkClientTest {

  @Test
  fun blankApiKeyReturnsFailureForEveryProvider() = runTest {
    for (provider in AiProviderOption.entries) {
      val result =
        AiNetworkClient.generateCompanionReply(
          provider = provider,
          apiKey = "   ",
          systemInstruction = "system",
          userMessage = "hello",
        )
      assertTrue(result.isFailure)
      assertTrue(result.exceptionOrNull()?.message.orEmpty().contains(provider.displayName))
    }
  }

  @Test
  fun allProviderOptionsExposeHttpsKeyUrlsAndLabels() {
    assertEquals(6, AiProviderOption.entries.size)
    AiProviderOption.entries.forEach { provider ->
      assertTrue(provider.apiKeyUrl.startsWith("https://"))
      assertTrue(provider.displayName.isNotBlank())
      assertTrue(provider.labelText.isNotBlank())
      assertTrue(provider.placeholder.isNotBlank())
      assertTrue(provider.keyPageButtonText.isNotBlank())
    }
  }
}
