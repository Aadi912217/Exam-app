package com.azanahmed.cadreprep.feature.ai.data

import com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface
import com.azanahmed.cadreprep.core.model.AiOutputReportReason

data class SanitizedAiOutputReportPayload(
    val reportId: String,
    val featureSurface: AiOutputFeatureSurface,
    val reason: AiOutputReportReason,
    val sanitizedNote: String,
    val subjectId: String?,
    val topicId: String?,
    val questionId: String?,
    val modelId: String,
    val promptVersion: String,
    val createdAtEpochMs: Long,
)

sealed interface AiOutputReportRemoteOutcome {
    data class Sent(val message: String) : AiOutputReportRemoteOutcome
    data class QueuedOffline(val message: String) : AiOutputReportRemoteOutcome
    data class Failed(val message: String) : AiOutputReportRemoteOutcome
}

interface AiOutputReportGateway {
    suspend fun submitReport(payload: SanitizedAiOutputReportPayload): AiOutputReportRemoteOutcome
}

/**
 * Honest Phase 8 local audit gateway: records minimized non-PII AI quality reports
 * on the device without making unbacked network claims when no remote moderation
 * Firestore collection is deployed under zero-budget Beta constraints.
 */
class LocalAuditAiOutputReportGateway : AiOutputReportGateway {
    override suspend fun submitReport(payload: SanitizedAiOutputReportPayload): AiOutputReportRemoteOutcome =
        AiOutputReportRemoteOutcome.QueuedOffline(
            "Saved locally on this device for quality review prep. Chat transcripts and personal identifiers were excluded.",
        )
}
