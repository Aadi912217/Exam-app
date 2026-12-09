package com.azanahmed.cadreprep.feature.ai.data

import com.azanahmed.cadreprep.feature.ai.domain.AiErrorKind
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException

object AiModelRouterPolicy {

    private val QUOTA_HTTP_REGEX = Regex("\\b429\\b")
    private val APP_CHECK_HTTP_REGEX = Regex("\\b(?:401|403)\\b")
    private val BAD_REQUEST_HTTP_REGEX = Regex("\\b400\\b")
    private val TRANSIENT_5XX_REGEX = Regex("\\b(?:502|503|504)\\b")

    private val QUOTA_PHRASES = listOf(
        "quota",
        "rate limit",
        "resource exhausted",
        "resource_exhausted",
        "too many requests",
    )

    private val TRANSIENT_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "deadline exceeded",
        "temporarily",
        "timeout",
    )

    /**
     * Explicit Phase 6 safety & availability rule:
     * - NEVER fail over on CancellationException, HTTP 400, HTTP 401/403 (App Check),
     *   or HTTP 429 / QuotaExceededException quota exhaustion.
     * - Fail over from gemini-4-hydrogen (LOW) to gemini-3.5-flash-lite (MINIMAL)
     *   only on timeouts or transient 503/504 service overload.
     */
    fun shouldFailoverToSecondary(error: Throwable): Boolean {
        if (error is TimeoutCancellationException || error is RequestTimeoutException) {
            return true
        }
        if (error is CancellationException) {
            return false
        }
        if (error is QuotaExceededException) {
            return false
        }

        val message = error.message.orEmpty().lowercase()
        if ("app check" in message || "appcheck" in message || APP_CHECK_HTTP_REGEX.containsMatchIn(message)) {
            return false
        }
        if (BAD_REQUEST_HTTP_REGEX.containsMatchIn(message)) {
            return false
        }
        if (QUOTA_HTTP_REGEX.containsMatchIn(message) || QUOTA_PHRASES.any { it in message }) {
            return false
        }
        if (error is ServerException) {
            return TRANSIENT_5XX_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return TRANSIENT_5XX_REGEX.containsMatchIn(message) ||
            TRANSIENT_PHRASES.any { it in message }
    }

    fun classifyErrorKind(error: Throwable): AiErrorKind {
        if (error is TimeoutCancellationException || error is RequestTimeoutException) {
            return AiErrorKind.TRANSIENT_UNAVAILABLE
        }
        if (error is CancellationException) {
            return AiErrorKind.CANCELLED
        }
        if (error is QuotaExceededException) {
            return AiErrorKind.QUOTA_EXCEEDED
        }
        if (error is AiPolicyBlockedException) {
            return AiErrorKind.POLICY_BLOCKED
        }

        val message = error.message.orEmpty().lowercase()
        return when {
            "app check" in message || "appcheck" in message || APP_CHECK_HTTP_REGEX.containsMatchIn(message) ->
                AiErrorKind.APP_CHECK_REJECTED
            QUOTA_HTTP_REGEX.containsMatchIn(message) || QUOTA_PHRASES.any { it in message } ->
                AiErrorKind.QUOTA_EXCEEDED
            TRANSIENT_5XX_REGEX.containsMatchIn(message) || TRANSIENT_PHRASES.any { it in message } ->
                AiErrorKind.TRANSIENT_UNAVAILABLE
            "network" in message || "unable to resolve host" in message || "failed to connect" in message ->
                AiErrorKind.OFFLINE
            else -> AiErrorKind.UNKNOWN
        }
    }

    fun userFacingMessage(kind: AiErrorKind): String = when (kind) {
        AiErrorKind.OFFLINE ->
            "AI Tutor needs an internet connection. Offline Practice, Mocks, Mistakes Revision, and Analytics remain available."
        AiErrorKind.AI_DISABLED ->
            "AI Study Assistant is turned off in Settings."
        AiErrorKind.CONSENT_REQUIRED ->
            "Review and accept the AI Study Assistant data notice before sending a prompt."
        AiErrorKind.APP_CHECK_REJECTED ->
            "App attestation failed (HTTP 403). Please verify your Firebase App Check setup or update the app."
        AiErrorKind.QUOTA_EXCEEDED ->
            "AI service quota is temporarily busy (rate limit reached). Please wait a while and try again—your offline study tools remain available."
        AiErrorKind.FIREBASE_UNCONFIGURED ->
            "Firebase AI Logic is not configured in this build environment."
        AiErrorKind.TRANSIENT_UNAVAILABLE ->
            "The AI Tutor took too long or is temporarily busy. Please try again shortly."
        AiErrorKind.INVALID_STRUCTURED_RESPONSE ->
            "Could not build a valid study plan matching your subjects and topics. Please try again."
        AiErrorKind.POLICY_BLOCKED ->
            "This question is not eligible for remote AI explanation in the current build."
        AiErrorKind.RATE_LIMIT_COOLDOWN ->
            "Please wait a moment before sending another AI request."
        AiErrorKind.CANCELLED ->
            "AI request cancelled."
        AiErrorKind.UNKNOWN ->
            "Unable to complete AI request right now. Please try again."
    }
}
