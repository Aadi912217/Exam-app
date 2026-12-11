package com.azanahmed.cadreprep.feature.ai.data

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.AiArtifactDao
import com.azanahmed.cadreprep.core.database.entity.AiOutputReportEntity
import com.azanahmed.cadreprep.core.database.entity.AiSavedArtifactEntity
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.AiArtifactType
import com.azanahmed.cadreprep.core.model.AiOutputReportStatus
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import com.azanahmed.cadreprep.core.network.ConnectivityMonitor
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.feature.ai.domain.AiConversationTurn
import com.azanahmed.cadreprep.feature.ai.domain.AiErrorKind
import com.azanahmed.cadreprep.feature.ai.domain.AiFailure
import com.azanahmed.cadreprep.feature.ai.domain.AiOutputReportInput
import com.azanahmed.cadreprep.feature.ai.domain.AiOutputReportSubmissionResult
import com.azanahmed.cadreprep.feature.ai.domain.AiQuestionContext
import com.azanahmed.cadreprep.feature.ai.domain.AiQuickPrompt
import com.azanahmed.cadreprep.feature.ai.domain.AiStreamState
import com.azanahmed.cadreprep.feature.ai.domain.AiTurnRole
import com.azanahmed.cadreprep.feature.ai.domain.SavedAiArtifactSummary
import com.azanahmed.cadreprep.feature.ai.domain.StudyMaterialNote
import com.azanahmed.cadreprep.feature.ai.domain.StudyMaterialStyle
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanDraft
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanFocusPreference
import com.azanahmed.cadreprep.feature.analytics.domain.AnalyticsOverview
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface AiTutorRepository {
    fun observeSavedArtifacts(type: AiArtifactType): Flow<List<SavedAiArtifactSummary>>

    suspend fun acceptConsent()

    suspend fun isConsentRequired(): Boolean

    suspend fun isAiEnabled(): Boolean

    fun explainQuestionStream(
        context: AiQuestionContext,
        preset: AiQuickPrompt?,
        followUpText: String?,
        priorTurns: List<AiConversationTurn>,
    ): Flow<AiStreamState>

    suspend fun generateStudyPlan(
        overview: AnalyticsOverview,
        subjects: List<Subject>,
        topics: List<Topic>,
        selectedAuthorityShortNames: List<String>,
        dailyQuestionTarget: Int,
        dailyMinutesBudget: Int,
        targetDays: Int,
        focusPreference: StudyPlanFocusPreference,
    ): Result<StudyPlanDraft>

    fun generateStudyMaterialStream(
        subject: Subject,
        topic: Topic,
        style: StudyMaterialStyle,
        customFocus: String?,
    ): Flow<AiStreamState>

    suspend fun saveStudyPlan(draft: StudyPlanDraft): String

    suspend fun saveStudyMaterial(note: StudyMaterialNote): String

    suspend fun deleteArtifact(artifactId: String)

    suspend fun clearSavedArtifacts(type: AiArtifactType)

    suspend fun submitAiOutputReport(input: AiOutputReportInput): AiOutputReportSubmissionResult
}

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultAiTutorRepository(
    private val aiTutorGateway: AiTutorGateway,
    private val aiArtifactDao: AiArtifactDao,
    private val activeOwnerProvider: ActiveOwnerProvider,
    private val preferencesRepository: PreferencesRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val usageLimiter: AiUsageLimiter,
    private val clock: AppClock,
    private val dispatchers: AppDispatchers,
    private val isDebugContentAllowed: Boolean,
    private val aiOutputReportGateway: AiOutputReportGateway = LocalAuditAiOutputReportGateway(),
) : AiTutorRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun observeSavedArtifacts(type: AiArtifactType): Flow<List<SavedAiArtifactSummary>> =
        flow {
            activeOwnerProvider.ensureInitialized()
            emit(Unit)
        }.flatMapLatest {
            activeOwnerProvider.activeOwnerId.flatMapLatest { ownerId ->
                aiArtifactDao.observeArtifacts(ownerId, type).map { entities ->
                    entities.map { it.toSummary() }
                }
            }
        }.flowOn(dispatchers.io)

    override suspend fun acceptConsent() {
        preferencesRepository.acceptAiDataConsent(
            version = AiPolicyConstants.CURRENT_CONSENT_VERSION,
            acceptedAtEpochMs = clock.nowEpochMs(),
        )
    }

    override suspend fun isConsentRequired(): Boolean {
        val prefs = preferencesRepository.userPreferences.first()
        return !prefs.aiDataUseConsentAccepted ||
            prefs.aiConsentVersionAccepted < AiPolicyConstants.CURRENT_CONSENT_VERSION
    }

    override suspend fun isAiEnabled(): Boolean =
        preferencesRepository.userPreferences.first().aiTutorEnabled

    override fun explainQuestionStream(
        context: AiQuestionContext,
        preset: AiQuickPrompt?,
        followUpText: String?,
        priorTurns: List<AiConversationTurn>,
    ): Flow<AiStreamState> = flow {
        val preflightFailure = checkPreflightFailure(
            questionContext = context,
        )
        if (preflightFailure != null) {
            emit(AiStreamState.Error(preflightFailure, priorTurns))
            return@flow
        }

        val requestKey = "q:${context.questionId}"
        when (val gate = usageLimiter.tryAcquire(requestKey)) {
            is UsageGateResult.RejectedDuplicate -> {
                emit(
                    AiStreamState.Error(
                        AiFailure(AiErrorKind.RATE_LIMIT_COOLDOWN, gate.message),
                        priorTurns,
                    ),
                )
                return@flow
            }
            is UsageGateResult.RejectedCooldown -> {
                emit(
                    AiStreamState.Error(
                        AiFailure(AiErrorKind.RATE_LIMIT_COOLDOWN, gate.message),
                        priorTurns,
                    ),
                )
                return@flow
            }
            is UsageGateResult.RejectedDailyCap -> {
                emit(
                    AiStreamState.Error(
                        AiFailure(AiErrorKind.QUOTA_EXCEEDED, gate.message),
                        priorTurns,
                    ),
                )
                return@flow
            }
            UsageGateResult.Allowed -> Unit
        }

        try {
            emit(AiStreamState.Loading)
            val boundedTurns = priorTurns.takeLast(AiPolicyConstants.MAX_CONVERSATION_TURNS * 2)
            val promptText = AiPromptFactory.buildQuestionExplanationPrompt(
                context = context,
                preset = preset,
                followUpText = followUpText,
            )
            val userDisplayTurnText = followUpText
                ?.let { AiPrivacySanitizer.sanitizeUserInput(it) }
                ?.takeIf { it.isNotBlank() }
                ?: preset?.label
                ?: AiQuickPrompt.WHY_CORRECT.label

            val gatewayHistory = boundedTurns.map { turn ->
                AiGatewayChatMessage(
                    role = if (turn.role == AiTurnRole.USER) "user" else "model",
                    text = turn.text,
                )
            }

            var finalFullText = ""
            var usedModel = AiPolicyConstants.PRIMARY_MODEL_ID
            aiTutorGateway.streamText(
                AiTextGatewayRequest(
                    systemInstruction = AiPromptFactory.questionTutorSystemInstruction,
                    prompt = promptText,
                    history = gatewayHistory,
                    maxOutputTokens = 2048,
                ),
            ).collect { event ->
                when (event) {
                    is AiGatewayStreamEvent.Partial -> {
                        usedModel = event.modelId
                        emit(
                            AiStreamState.Streaming(
                                partialText = AiResponseValidator.sanitizeDisplayText(event.text),
                                modelId = event.modelId,
                            ),
                        )
                    }
                    is AiGatewayStreamEvent.Completed -> {
                        usedModel = event.modelId
                        finalFullText = AiResponseValidator.sanitizeDisplayText(event.fullText)
                    }
                }
            }

            if (finalFullText.isBlank()) {
                emit(
                    AiStreamState.Error(
                        AiFailure(
                            AiErrorKind.UNKNOWN,
                            "AI Tutor returned an empty response. Please try again.",
                        ),
                        boundedTurns,
                    ),
                )
            } else {
                val updatedHistory = (boundedTurns + listOf(
                    AiConversationTurn(role = AiTurnRole.USER, text = userDisplayTurnText),
                    AiConversationTurn(role = AiTurnRole.MODEL, text = finalFullText, modelId = usedModel),
                )).takeLast(AiPolicyConstants.MAX_CONVERSATION_TURNS * 2)
                emit(
                    AiStreamState.Success(
                        fullText = finalFullText,
                        modelId = usedModel,
                        turns = updatedHistory,
                    ),
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val kind = AiModelRouterPolicy.classifyErrorKind(t)
            emit(
                AiStreamState.Error(
                    failure = AiFailure(
                        kind = kind,
                        userMessage = AiModelRouterPolicy.userFacingMessage(kind),
                        technicalReason = t.message,
                    ),
                    priorTurns = priorTurns,
                ),
            )
        } finally {
            withContext(NonCancellable) {
                usageLimiter.release(requestKey)
            }
        }
    }.flowOn(dispatchers.io)

    override suspend fun generateStudyPlan(
        overview: AnalyticsOverview,
        subjects: List<Subject>,
        topics: List<Topic>,
        selectedAuthorityShortNames: List<String>,
        dailyQuestionTarget: Int,
        dailyMinutesBudget: Int,
        targetDays: Int,
        focusPreference: StudyPlanFocusPreference,
    ): Result<StudyPlanDraft> = withContext(dispatchers.io) {
        val preflightFailure = checkPreflightFailure(questionContext = null)
        if (preflightFailure != null) {
            return@withContext Result.failure(AiRepositoryException(preflightFailure))
        }

        val requestKey = "study_plan"
        when (val gate = usageLimiter.tryAcquire(requestKey)) {
            is UsageGateResult.RejectedDuplicate ->
                return@withContext Result.failure(
                    AiRepositoryException(AiFailure(AiErrorKind.RATE_LIMIT_COOLDOWN, gate.message)),
                )
            is UsageGateResult.RejectedCooldown ->
                return@withContext Result.failure(
                    AiRepositoryException(AiFailure(AiErrorKind.RATE_LIMIT_COOLDOWN, gate.message)),
                )
            is UsageGateResult.RejectedDailyCap ->
                return@withContext Result.failure(
                    AiRepositoryException(AiFailure(AiErrorKind.QUOTA_EXCEEDED, gate.message)),
                )
            UsageGateResult.Allowed -> Unit
        }

        try {
            val minimized = AiPrivacySanitizer.buildMinimizedStudyPlanInput(
                overview = overview,
                subjects = subjects,
                topics = topics,
                selectedAuthorityShortNames = selectedAuthorityShortNames,
                dailyQuestionTarget = dailyQuestionTarget,
                dailyMinutesBudget = dailyMinutesBudget,
                targetDays = targetDays,
                focusPreference = focusPreference,
            )
            val basePrompt = AiPromptFactory.buildStudyPlanPrompt(minimized)

            val attempt1 = aiTutorGateway.generateStudyPlanJson(
                AiJsonGatewayRequest(
                    systemInstruction = AiPromptFactory.studyPlanSystemInstruction,
                    prompt = basePrompt,
                    maxOutputTokens = 4096,
                ),
            )
            val parsed1 = AiResponseValidator.parseAndValidateStudyPlan(
                rawJson = attempt1.jsonText,
                modelId = attempt1.modelId,
                validSubjectIds = minimized.validSubjectIds,
                validTopicIds = minimized.validTopicIds,
                topicToSubjectMap = minimized.topicToSubjectMap,
                expectedMaxDays = minimized.targetDays,
            )
            if (parsed1.isSuccess) {
                return@withContext parsed1
            }

            // Maximum 1 controlled retry with explicit schema validation error
            val retryPrompt = AiPromptFactory.buildStudyPlanRepairPrompt(
                originalPrompt = basePrompt,
                validationError = parsed1.exceptionOrNull()?.message ?: "Invalid schema or ID",
            )
            val attempt2 = aiTutorGateway.generateStudyPlanJson(
                AiJsonGatewayRequest(
                    systemInstruction = AiPromptFactory.studyPlanSystemInstruction,
                    prompt = retryPrompt,
                    maxOutputTokens = 4096,
                ),
            )
            val parsed2 = AiResponseValidator.parseAndValidateStudyPlan(
                rawJson = attempt2.jsonText,
                modelId = attempt2.modelId,
                validSubjectIds = minimized.validSubjectIds,
                validTopicIds = minimized.validTopicIds,
                topicToSubjectMap = minimized.topicToSubjectMap,
                expectedMaxDays = minimized.targetDays,
            )
            if (parsed2.isSuccess) {
                return@withContext parsed2
            }

            return@withContext Result.failure(
                AiRepositoryException(
                    AiFailure(
                        kind = AiErrorKind.INVALID_STRUCTURED_RESPONSE,
                        userMessage = AiModelRouterPolicy.userFacingMessage(AiErrorKind.INVALID_STRUCTURED_RESPONSE),
                        technicalReason = parsed2.exceptionOrNull()?.message,
                    ),
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val kind = AiModelRouterPolicy.classifyErrorKind(t)
            return@withContext Result.failure(
                AiRepositoryException(
                    AiFailure(
                        kind = kind,
                        userMessage = AiModelRouterPolicy.userFacingMessage(kind),
                        technicalReason = t.message,
                    ),
                ),
            )
        } finally {
            withContext(NonCancellable) {
                usageLimiter.release(requestKey)
            }
        }
    }

    override fun generateStudyMaterialStream(
        subject: Subject,
        topic: Topic,
        style: StudyMaterialStyle,
        customFocus: String?,
    ): Flow<AiStreamState> = flow {
        val preflightFailure = checkPreflightFailure(questionContext = null)
        if (preflightFailure != null) {
            emit(AiStreamState.Error(preflightFailure))
            return@flow
        }

        val requestKey = "material:${topic.id}"
        when (val gate = usageLimiter.tryAcquire(requestKey)) {
            is UsageGateResult.RejectedDuplicate -> {
                emit(AiStreamState.Error(AiFailure(AiErrorKind.RATE_LIMIT_COOLDOWN, gate.message)))
                return@flow
            }
            is UsageGateResult.RejectedCooldown -> {
                emit(AiStreamState.Error(AiFailure(AiErrorKind.RATE_LIMIT_COOLDOWN, gate.message)))
                return@flow
            }
            is UsageGateResult.RejectedDailyCap -> {
                emit(AiStreamState.Error(AiFailure(AiErrorKind.QUOTA_EXCEEDED, gate.message)))
                return@flow
            }
            UsageGateResult.Allowed -> Unit
        }

        try {
            emit(AiStreamState.Loading)
            val prompt = AiPromptFactory.buildStudyMaterialPrompt(
                subjectName = subject.name,
                topicName = topic.name,
                style = style,
                supportsTemporalExpiry = subject.supportsTemporalExpiry,
                customFocus = customFocus,
            )
            var fullText = ""
            var usedModel = AiPolicyConstants.PRIMARY_MODEL_ID
            aiTutorGateway.streamText(
                AiTextGatewayRequest(
                    systemInstruction = AiPromptFactory.studyMaterialSystemInstruction,
                    prompt = prompt,
                    maxOutputTokens = 2048,
                ),
            ).collect { event ->
                when (event) {
                    is AiGatewayStreamEvent.Partial -> {
                        usedModel = event.modelId
                        emit(
                            AiStreamState.Streaming(
                                partialText = AiResponseValidator.sanitizeDisplayText(event.text),
                                modelId = event.modelId,
                            ),
                        )
                    }
                    is AiGatewayStreamEvent.Completed -> {
                        usedModel = event.modelId
                        fullText = AiResponseValidator.sanitizeDisplayText(event.fullText)
                    }
                }
            }

            if (fullText.isBlank()) {
                emit(
                    AiStreamState.Error(
                        AiFailure(AiErrorKind.UNKNOWN, "AI returned empty study material. Please try again."),
                    ),
                )
            } else {
                emit(
                    AiStreamState.Success(
                        fullText = fullText,
                        modelId = usedModel,
                        turns = listOf(AiConversationTurn(AiTurnRole.MODEL, fullText, usedModel)),
                    ),
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val kind = AiModelRouterPolicy.classifyErrorKind(t)
            emit(
                AiStreamState.Error(
                    AiFailure(
                        kind = kind,
                        userMessage = AiModelRouterPolicy.userFacingMessage(kind),
                        technicalReason = t.message,
                    ),
                ),
            )
        } finally {
            withContext(NonCancellable) {
                usageLimiter.release(requestKey)
            }
        }
    }.flowOn(dispatchers.io)

    override suspend fun saveStudyPlan(draft: StudyPlanDraft): String = withContext(dispatchers.io) {
        val ownerId = activeOwnerProvider.ensureInitialized()
        val now = clock.nowEpochMs()
        val artifactId = "plan_${UUID.randomUUID()}"
        val contentJson = json.encodeToString(draft)
        aiArtifactDao.upsertArtifact(
            AiSavedArtifactEntity(
                artifactId = artifactId,
                ownerId = ownerId,
                artifactType = AiArtifactType.STUDY_PLAN,
                title = draft.planTitle,
                subjectId = draft.days.firstOrNull()?.subjectId,
                topicId = draft.days.firstOrNull()?.topicId,
                contentJson = contentJson,
                summaryText = draft.summary,
                modelId = draft.modelId.ifBlank { AiPolicyConstants.PRIMARY_MODEL_ID },
                promptVersion = draft.promptVersion,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
        artifactId
    }

    override suspend fun saveStudyMaterial(note: StudyMaterialNote): String = withContext(dispatchers.io) {
        val ownerId = activeOwnerProvider.ensureInitialized()
        val now = clock.nowEpochMs()
        val artifactId = "note_${UUID.randomUUID()}"
        val contentJson = json.encodeToString(note)
        val preview = note.markdownBody.lines().firstOrNull { it.isNotBlank() }.orEmpty().take(160)
        aiArtifactDao.upsertArtifact(
            AiSavedArtifactEntity(
                artifactId = artifactId,
                ownerId = ownerId,
                artifactType = AiArtifactType.STUDY_MATERIAL,
                title = note.title,
                subjectId = note.subjectId,
                topicId = note.topicId,
                contentJson = contentJson,
                summaryText = preview,
                modelId = note.modelId.ifBlank { AiPolicyConstants.PRIMARY_MODEL_ID },
                promptVersion = note.promptVersion,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
        artifactId
    }

    override suspend fun deleteArtifact(artifactId: String) {
        withContext(dispatchers.io) {
            val ownerId = activeOwnerProvider.ensureInitialized()
            aiArtifactDao.deleteArtifact(artifactId, ownerId)
        }
    }

    override suspend fun clearSavedArtifacts(type: AiArtifactType) {
        withContext(dispatchers.io) {
            val ownerId = activeOwnerProvider.ensureInitialized()
            aiArtifactDao.deleteByTypeForOwner(ownerId, type)
        }
    }

    override suspend fun submitAiOutputReport(input: AiOutputReportInput): AiOutputReportSubmissionResult =
        withContext(dispatchers.io) {
            val ownerId = activeOwnerProvider.ensureInitialized()
            val now = clock.nowEpochMs()
            val reportId = "ai_rep_${UUID.randomUUID()}"
            val sanitizedNote = AiPrivacySanitizer.sanitizeUserInput(input.optionalNote)
            val modelId = input.modelId.ifBlank { AiPolicyConstants.PRIMARY_MODEL_ID }
            val promptVersion = input.promptVersion.ifBlank { AiPolicyConstants.PROMPT_VERSION }

            val baseEntity = AiOutputReportEntity(
                reportId = reportId,
                ownerId = ownerId,
                featureSurface = input.featureSurface,
                reason = input.reason,
                sanitizedNote = sanitizedNote,
                subjectId = input.subjectId,
                topicId = input.topicId,
                questionId = input.questionId,
                modelId = modelId,
                promptVersion = promptVersion,
                reportStatus = AiOutputReportStatus.QUEUED_OFFLINE,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )

            if (!connectivityMonitor.isNetworkConnected()) {
                aiArtifactDao.upsertOutputReport(baseEntity)
                return@withContext AiOutputReportSubmissionResult.SavedOffline(
                    reportId = reportId,
                    message = "You are offline. Report saved locally on this device without personal identifiers or chat history.",
                )
            }

            val payload = SanitizedAiOutputReportPayload(
                reportId = reportId,
                featureSurface = input.featureSurface,
                reason = input.reason,
                sanitizedNote = sanitizedNote,
                subjectId = input.subjectId,
                topicId = input.topicId,
                questionId = input.questionId,
                modelId = modelId,
                promptVersion = promptVersion,
                createdAtEpochMs = now,
            )

            val outcome = runCatching {
                aiOutputReportGateway.submitReport(payload)
            }.getOrElse { error ->
                AiOutputReportRemoteOutcome.Failed(
                    error.message ?: "Unable to transmit report right now; saved locally on this device.",
                )
            }

            when (outcome) {
                is AiOutputReportRemoteOutcome.Sent -> {
                    aiArtifactDao.upsertOutputReport(
                        baseEntity.copy(reportStatus = AiOutputReportStatus.SUBMITTED),
                    )
                    AiOutputReportSubmissionResult.Submitted(
                        reportId = reportId,
                        message = outcome.message,
                    )
                }
                is AiOutputReportRemoteOutcome.QueuedOffline -> {
                    aiArtifactDao.upsertOutputReport(
                        baseEntity.copy(reportStatus = AiOutputReportStatus.QUEUED_OFFLINE),
                    )
                    AiOutputReportSubmissionResult.SavedOffline(
                        reportId = reportId,
                        message = outcome.message,
                    )
                }
                is AiOutputReportRemoteOutcome.Failed -> {
                    aiArtifactDao.upsertOutputReport(
                        baseEntity.copy(reportStatus = AiOutputReportStatus.FAILED),
                    )
                    AiOutputReportSubmissionResult.Failed(
                        reportId = reportId,
                        message = outcome.message,
                    )
                }
            }
        }

    private suspend fun checkPreflightFailure(
        questionContext: AiQuestionContext?,
    ): AiFailure? {
        val prefs = preferencesRepository.userPreferences.first()
        if (!prefs.aiTutorEnabled) {
            return AiFailure(
                kind = AiErrorKind.AI_DISABLED,
                userMessage = AiModelRouterPolicy.userFacingMessage(AiErrorKind.AI_DISABLED),
            )
        }
        if (!prefs.aiDataUseConsentAccepted ||
            prefs.aiConsentVersionAccepted < AiPolicyConstants.CURRENT_CONSENT_VERSION
        ) {
            return AiFailure(
                kind = AiErrorKind.CONSENT_REQUIRED,
                userMessage = AiModelRouterPolicy.userFacingMessage(AiErrorKind.CONSENT_REQUIRED),
            )
        }
        if (!connectivityMonitor.isNetworkConnected()) {
            return AiFailure(
                kind = AiErrorKind.OFFLINE,
                userMessage = AiModelRouterPolicy.userFacingMessage(AiErrorKind.OFFLINE),
            )
        }
        if (!aiTutorGateway.isConfigured()) {
            return AiFailure(
                kind = AiErrorKind.FIREBASE_UNCONFIGURED,
                userMessage = AiModelRouterPolicy.userFacingMessage(AiErrorKind.FIREBASE_UNCONFIGURED),
            )
        }
        if (questionContext != null) {
            val eligibility = AiPrivacySanitizer.validateQuestionEligibilityForRemoteAi(
                context = questionContext,
                isDebugContentAllowed = isDebugContentAllowed,
            )
            if (eligibility.isFailure) {
                return AiFailure(
                    kind = AiErrorKind.POLICY_BLOCKED,
                    userMessage = eligibility.exceptionOrNull()?.message
                        ?: AiModelRouterPolicy.userFacingMessage(AiErrorKind.POLICY_BLOCKED),
                )
            }
        }
        return null
    }
}

class AiRepositoryException(val failure: AiFailure) : IllegalStateException(failure.userMessage)

private fun AiSavedArtifactEntity.toSummary(): SavedAiArtifactSummary = SavedAiArtifactSummary(
    artifactId = artifactId,
    artifactType = artifactType,
    title = title,
    subjectId = subjectId,
    topicId = topicId,
    contentJson = contentJson,
    summaryText = summaryText,
    modelId = modelId,
    promptVersion = promptVersion,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)
