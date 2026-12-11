package com.example

import com.example.ai.CoachConfigStore
import com.example.ai.CoachConnectionConfig
import com.example.ai.CoachConnectionMode
import com.example.ai.CoachProviderPreset
import com.example.ai.QwenStreamClient
import com.example.viewmodel.AiCoachViewModel
import com.example.viewmodel.CoachRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCoachErrorHandlingTest {

    @Test
    fun resolveModelMapsRolesToSelectedProviderPreset() {
        assertEquals(
            "qwen-plus",
            AiCoachViewModel.resolveModel(CoachRole.SCHEDULE_COACH, CoachProviderPreset.QWEN_DASHSCOPE)
        )
        assertEquals(
            "qwen-turbo",
            AiCoachViewModel.resolveModel(CoachRole.QUICK_SPRINT, CoachProviderPreset.QWEN_DASHSCOPE)
        )
        assertEquals(
            "qwen-max",
            AiCoachViewModel.resolveModel(CoachRole.DEEP_STRATEGIST, CoachProviderPreset.QWEN_DASHSCOPE)
        )
        assertEquals(
            "qwen/qwen3-32b:free",
            AiCoachViewModel.resolveModel(CoachRole.WORKFLOW_ARCHITECT, CoachProviderPreset.OPENROUTER_FREE)
        )
        assertEquals(
            "openai/gpt-oss-20b",
            AiCoachViewModel.resolveModel(CoachRole.QUICK_SPRINT, CoachProviderPreset.GROQ_FREE)
        )
    }

    @Test
    fun proxyModeSendsTierAliasesSoServerPicksModel() {
        val proxy = com.example.ai.CoachConnectionConfig(
            proxyUrl = "https://example.workers.dev",
            providerPreset = CoachProviderPreset.GROQ_FREE
        )
        assertEquals("qwen-turbo", AiCoachViewModel.modelFor(CoachRole.QUICK_SPRINT, proxy))
        assertEquals("qwen-max", AiCoachViewModel.modelFor(CoachRole.DEEP_STRATEGIST, proxy))
        val byok = proxy.copy(customApiKey = "gsk_x", preferByokOverProxy = true)
        assertEquals("openai/gpt-oss-120b", AiCoachViewModel.modelFor(CoachRole.SCHEDULE_COACH, byok))
    }

    @Test
    fun stripReasoningRemovesThinkBlocksIncludingOpenOnes() {
        assertEquals("Answer", AiCoachViewModel.stripReasoning("<think>plan it</think>\nAnswer"))
        assertEquals("", AiCoachViewModel.stripReasoning("<think>still thinking"))
        assertEquals("Plain reply", AiCoachViewModel.stripReasoning("Plain reply"))
    }

    @Test
    fun proxyHealthParsing() {
        assertEquals(
            com.example.ai.ProxyHealth.NeedsServerKey,
            QwenStreamClient.parseProxyHealth(200, """{"ok":true,"configured":false,"provider":"dashscope"}""")
        )
        assertEquals(
            com.example.ai.ProxyHealth.Ready("groq"),
            QwenStreamClient.parseProxyHealth(200, """{"ok":true,"configured":true,"provider":"groq"}""")
        )
        assertEquals(com.example.ai.ProxyHealth.Unreachable, QwenStreamClient.parseProxyHealth(502, ""))
    }

    @Test
    fun missingServerKeyErrorIsDetected() {
        assertTrue(QwenStreamClient.isMissingServerKeyError("""{"error":"...","code":"missing_api_key"}"""))
        assertTrue(QwenStreamClient.isMissingServerKeyError("""{"error":"Server misconfigured: missing AI_API_KEY secret."}"""))
    }

    @Test
    fun connectionConfigResolvesProxyByokAndUnconfiguredModes() {
        val unconfigured = CoachConnectionConfig(proxyUrl = "", customApiKey = "")
        assertEquals(CoachConnectionMode.UNCONFIGURED, unconfigured.activeMode)
        assertFalse(unconfigured.isReady)

        val proxyOnly = CoachConnectionConfig(
            proxyUrl = "https://dayflow-coach.example.workers.dev",
            customApiKey = ""
        )
        assertEquals(CoachConnectionMode.PROXY, proxyOnly.activeMode)
        assertTrue(proxyOnly.isReady)

        val bothProxyPreferred = CoachConnectionConfig(
            proxyUrl = "https://dayflow-coach.example.workers.dev",
            customApiKey = "sk-user-key",
            preferByokOverProxy = false
        )
        assertEquals(CoachConnectionMode.PROXY, bothProxyPreferred.activeMode)

        val bothByokPreferred = bothProxyPreferred.copy(preferByokOverProxy = true)
        assertEquals(CoachConnectionMode.BYOK, bothByokPreferred.activeMode)
    }

    @Test
    fun endpointValidationRequiresHttpsOrLocalhost() {
        assertTrue(CoachConfigStore.isValidEndpointUrl("https://dayflow-coach.workers.dev"))
        assertTrue(CoachConfigStore.isValidEndpointUrl("http://localhost:8787"))
        assertTrue(CoachConfigStore.isValidEndpointUrl("http://10.0.2.2:8787"))
        assertFalse(CoachConfigStore.isValidEndpointUrl("http://insecure.example.com"))
        assertFalse(CoachConfigStore.isValidEndpointUrl("not-a-url"))
        assertFalse(CoachConfigStore.isValidEndpointUrl(""))
    }

    @Test
    fun extractSuggestedTasksParsesAndClampsActionItems() {
        val reply = """
            Here is your focused plan for today:
            - [25m] **Draft architecture spec**
            * [45 mins] Review pull requests
            3) [5m] Quick inbox triage
            - [25m] Draft architecture spec
            - [90m] Deep coding sprint
            - [30m] Evening reflection
        """.trimIndent()

        val extracted = AiCoachViewModel.extractSuggestedTasks(reply)
        assertEquals(4, extracted.size)
        assertEquals("Draft architecture spec", extracted[0].title)
        assertEquals(25, extracted[0].durationMinutes)
        assertEquals("Review pull requests", extracted[1].title)
        assertEquals(45, extracted[1].durationMinutes)
        assertEquals("Quick inbox triage", extracted[2].title)
        assertEquals(10, extracted[2].durationMinutes) // clamped from 5 -> 10
        assertEquals("Deep coding sprint", extracted[3].title)
        assertEquals(90, extracted[3].durationMinutes)
    }

    @Test
    fun errorFormattingProducesHelpfulActionableMessages() {
        assertTrue(
            AiCoachViewModel.formatCoachErrorMessage("Unable to resolve host dashscope")
                .contains("Offline or unreachable", ignoreCase = true)
        )
        assertTrue(
            AiCoachViewModel.formatCoachErrorMessage("")
                .contains("Unable to reach AI Coach", ignoreCase = true)
        )
        assertTrue(QwenStreamClient.formatHttpError(401, "").contains("401"))
        assertTrue(QwenStreamClient.formatHttpError(429, "").contains("429"))
        assertTrue(QwenStreamClient.formatHttpError(503, "").contains("503"))
    }
}
