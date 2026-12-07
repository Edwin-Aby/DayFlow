package com.example

import com.example.viewmodel.AiCoachViewModel
import com.example.viewmodel.CoachRole
import com.google.firebase.ai.type.ThinkingLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCoachErrorHandlingTest {

    @Test
    fun coachRolesUseSupportedModelsAndValidThinkingLevels() {
        assertEquals("gemini-4-hydrogen", CoachRole.SCHEDULE_COACH.modelName)
        assertEquals(ThinkingLevel.LOW, CoachRole.SCHEDULE_COACH.thinkingLevel)
        assertTrue(CoachRole.SCHEDULE_COACH.hasFallback)

        assertEquals("gemini-3.5-flash-lite", CoachRole.QUICK_SPRINT.modelName)
        assertEquals(ThinkingLevel.MINIMAL, CoachRole.QUICK_SPRINT.thinkingLevel)
        assertFalse(CoachRole.QUICK_SPRINT.hasFallback)

        assertEquals("gemini-3.8-flash", CoachRole.DEEP_STRATEGIST.modelName)
        assertEquals(ThinkingLevel.LOW, CoachRole.DEEP_STRATEGIST.thinkingLevel)
        assertTrue(CoachRole.DEEP_STRATEGIST.hasFallback)

        assertEquals("gemini-4-hydrogen", CoachRole.WORKFLOW_ARCHITECT.modelName)
        assertEquals(ThinkingLevel.LOW, CoachRole.WORKFLOW_ARCHITECT.thinkingLevel)
        assertTrue(CoachRole.WORKFLOW_ARCHITECT.hasFallback)
    }

    @Test
    fun transientDetectionSkipsNonTransientBillingOrAppCheckErrors() {
        val billingMsg =
            "The Gemini API free tier is not available for this project. Please set up billing."
        assertFalse(AiCoachViewModel.isTransientServerMessage(billingMsg))

        val formatted = AiCoachViewModel.formatCoachErrorMessage(billingMsg)
        assertTrue(formatted.contains("free tier", ignoreCase = true))
        assertTrue(formatted.contains("Schedule, Focus, Habits, Rewards", ignoreCase = false))

        val appCheckMsg = "HTTP 403 App Check token rejected"
        assertFalse(AiCoachViewModel.isTransientServerMessage(appCheckMsg))
        assertTrue(AiCoachViewModel.formatCoachErrorMessage(appCheckMsg).contains("403"))
    }

    @Test
    fun transientDetectionRetries503OverloadAndRateLimitMessages() {
        assertTrue(AiCoachViewModel.isTransientServerMessage("503 Service unavailable due to high demand"))
        assertTrue(AiCoachViewModel.isTransientServerMessage("429 Too many requests"))
        assertTrue(AiCoachViewModel.isTransientServerMessage("504 Deadline exceeded"))
    }
}
