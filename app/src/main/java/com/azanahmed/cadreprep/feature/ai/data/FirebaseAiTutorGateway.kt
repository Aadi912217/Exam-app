package com.azanahmed.cadreprep.feature.ai.data

import android.util.Log
import com.azanahmed.cadreprep.core.firebase.FirebaseEnvironment
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

data class AiGatewayChatMessage(
    val role: String,
    val text: String,
)

data class AiTextGatewayRequest(
    val systemInstruction: String,
    val prompt: String,
    val history: List<AiGatewayChatMessage> = emptyList(),
    val maxOutputTokens: Int = 2048,
)

data class AiJsonGatewayRequest(
    val systemInstruction: String,
    val prompt: String,
    val maxOutputTokens: Int = 4096,
)

sealed interface AiGatewayStreamEvent {
    data class Partial(val text: String, val modelId: String) : AiGatewayStreamEvent
    data class Completed(val fullText: String, val modelId: String) : AiGatewayStreamEvent
}

data class AiGatewayJsonResult(
    val jsonText: String,
    val modelId: String,
)

interface AiTutorGateway {
    fun isConfigured(): Boolean
    fun streamText(request: AiTextGatewayRequest): Flow<AiGatewayStreamEvent>
    suspend fun generateStudyPlanJson(request: AiJsonGatewayRequest): AiGatewayJsonResult
}

class FirebaseAiTutorGateway(
    private val firebaseEnvironment: FirebaseEnvironment,
) : AiTutorGateway {

    override fun isConfigured(): Boolean = firebaseEnvironment.firebaseApp != null

    private fun buildTextModel(
        modelId: String,
        level: ThinkingLevel,
        systemInstructionText: String,
        maxTokens: Int,
    ): GenerativeModel {
        val app = firebaseEnvironment.firebaseApp
            ?: throw IllegalStateException("FirebaseApp is unavailable for Firebase AI Logic.")
        return Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelId,
            generationConfig = generationConfig {
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemInstructionText) },
        )
    }

    private fun buildStudyPlanSchema(): Schema = Schema.obj(
        properties = mapOf(
            "planTitle" to Schema.string(description = "Concise title for the personalized study plan"),
            "summary" to Schema.string(description = "2-3 sentence summary referencing the user's focus areas without claiming official exam weights"),
            "dailyMinutesTarget" to Schema.integer(description = "Recommended daily study minutes between 15 and 180"),
            "cautionNote" to Schema.string(description = "Brief reminder that the plan is AI-suggested and to check official syllabus notices"),
            "days" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dayNumber" to Schema.integer(description = "1-based day index"),
                        "dayLabel" to Schema.string(description = "Short label like Day 1"),
                        "focusTitle" to Schema.string(description = "Clear action title for the day"),
                        "actionType" to Schema.enumeration(
                            values = listOf(
                                "PRACTICE_TOPIC",
                                "REVISE_MISTAKES",
                                "PRACTICE_SUBJECT",
                                "DAILY_CHALLENGE",
                                "MOCK_BLUEPRINT",
                            ),
                            description = "Action route type matching CadrePrep study modes",
                        ),
                        "subjectId" to Schema.string(
                            description = "Must match a valid subjectId from prompt taxonomy or be omitted",
                            nullable = true,
                        ),
                        "topicId" to Schema.string(
                            description = "Must match a valid topicId from prompt taxonomy or be omitted",
                            nullable = true,
                        ),
                        "estimatedMinutes" to Schema.integer(description = "Recommended minutes between 10 and 180"),
                        "recommendedQuestions" to Schema.integer(description = "Recommended questions between 5 and 60"),
                        "rationale" to Schema.string(description = "1-2 sentence explanation tied to weak topics or mistakes"),
                    ),
                    optionalProperties = listOf("subjectId", "topicId"),
                ),
                description = "3 to 7 daily study action items",
            ),
        ),
    )

    private fun buildStudyPlanModel(
        modelId: String,
        level: ThinkingLevel,
        systemInstructionText: String,
        maxTokens: Int,
    ): GenerativeModel {
        val app = firebaseEnvironment.firebaseApp
            ?: throw IllegalStateException("FirebaseApp is unavailable for Firebase AI Logic.")
        return Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelId,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = buildStudyPlanSchema()
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemInstructionText) },
        )
    }

    override fun streamText(request: AiTextGatewayRequest): Flow<AiGatewayStreamEvent> = flow {
        val historyContents: List<Content> = request.history.map { turn ->
            content(role = turn.role) { text(turn.text) }
        }

        val primary = buildTextModel(
            modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
            level = ThinkingLevel.LOW,
            systemInstructionText = request.systemInstruction,
            maxTokens = request.maxOutputTokens,
        )
        val fallback = buildTextModel(
            modelId = AiPolicyConstants.FALLBACK_MODEL_ID,
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = request.systemInstruction,
            maxTokens = request.maxOutputTokens,
        )

        var usedFallback = false
        try {
            val fullText = withTimeout(AiPolicyConstants.PRIMARY_TIMEOUT_MS) {
                streamWithModel(
                    model = primary,
                    modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                    history = historyContents,
                    prompt = request.prompt,
                    emitChunk = { chunk -> emit(chunk) },
                )
            }
            emit(AiGatewayStreamEvent.Completed(fullText, AiPolicyConstants.PRIMARY_MODEL_ID))
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary text model timed out; failing over to fallback", e)
            usedFallback = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!AiModelRouterPolicy.shouldFailoverToSecondary(e)) {
                Log.e(TAG, "Non-failover AI error from primary model", e)
                throw e
            }
            Log.w(TAG, "Primary text model hit transient 5xx/overload; failing over to fallback", e)
            usedFallback = true
        }

        if (usedFallback) {
            val fallbackText = withTimeout(AiPolicyConstants.FALLBACK_TIMEOUT_MS) {
                streamWithModel(
                    model = fallback,
                    modelId = AiPolicyConstants.FALLBACK_MODEL_ID,
                    history = historyContents,
                    prompt = request.prompt,
                    emitChunk = { chunk -> emit(chunk) },
                )
            }
            emit(AiGatewayStreamEvent.Completed(fallbackText, AiPolicyConstants.FALLBACK_MODEL_ID))
        }
    }

    override suspend fun generateStudyPlanJson(request: AiJsonGatewayRequest): AiGatewayJsonResult {
        val primary = buildStudyPlanModel(
            modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
            level = ThinkingLevel.LOW,
            systemInstructionText = request.systemInstruction,
            maxTokens = request.maxOutputTokens,
        )
        val fallback = buildStudyPlanModel(
            modelId = AiPolicyConstants.FALLBACK_MODEL_ID,
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = request.systemInstruction,
            maxTokens = request.maxOutputTokens,
        )

        try {
            val json = withTimeout(AiPolicyConstants.PRIMARY_TIMEOUT_MS) {
                collectJsonStream(primary, request.prompt)
            }
            return AiGatewayJsonResult(jsonText = json, modelId = AiPolicyConstants.PRIMARY_MODEL_ID)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary structured plan timed out; failing over to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!AiModelRouterPolicy.shouldFailoverToSecondary(e)) {
                Log.e(TAG, "Non-failover AI error during structured study plan", e)
                throw e
            }
            Log.w(TAG, "Primary structured plan hit transient error; failing over to fallback", e)
        }

        val fallbackJson = withTimeout(AiPolicyConstants.FALLBACK_TIMEOUT_MS) {
            collectJsonStream(fallback, request.prompt)
        }
        return AiGatewayJsonResult(jsonText = fallbackJson, modelId = AiPolicyConstants.FALLBACK_MODEL_ID)
    }

    private suspend fun streamWithModel(
        model: GenerativeModel,
        modelId: String,
        history: List<Content>,
        prompt: String,
        emitChunk: suspend (AiGatewayStreamEvent) -> Unit,
    ): String {
        val buffer = StringBuilder()
        val responseFlow = if (history.isEmpty()) {
            model.generateContentStream(prompt)
        } else {
            model.startChat(history = history).sendMessageStream(prompt)
        }
        responseFlow.collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                emitChunk(AiGatewayStreamEvent.Partial(buffer.toString(), modelId))
            }
        }
        return buffer.toString()
    }

    private suspend fun collectJsonStream(
        model: GenerativeModel,
        prompt: String,
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    companion object {
        private const val TAG = "FirebaseAiGateway"
    }
}
