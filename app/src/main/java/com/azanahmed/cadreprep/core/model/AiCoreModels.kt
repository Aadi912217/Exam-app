package com.azanahmed.cadreprep.core.model

enum class AiArtifactType {
    STUDY_PLAN,
    STUDY_MATERIAL,
}

object AiPolicyConstants {
    const val CURRENT_CONSENT_VERSION = 1
    const val PRIMARY_MODEL_ID = "gemini-4-hydrogen"
    const val FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"
    const val PROMPT_VERSION = "cadreprep_ai_v1"
    const val MAX_FOLLOW_UP_CHARS = 500
    const val MAX_CONVERSATION_TURNS = 6
    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L
    const val MIN_COOLDOWN_BETWEEN_REQUESTS_MS = 1_500L
    const val DAILY_AI_REQUEST_SOFT_CAP = 60
}
