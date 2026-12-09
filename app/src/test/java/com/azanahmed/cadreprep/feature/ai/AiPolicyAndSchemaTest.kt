package com.azanahmed.cadreprep.feature.ai

import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.FakeConnectivityMonitor
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.feature.ai.data.AiGatewayJsonResult
import com.azanahmed.cadreprep.feature.ai.data.AiModelRouterPolicy
import com.azanahmed.cadreprep.feature.ai.data.AiPolicyBlockedException
import com.azanahmed.cadreprep.feature.ai.data.AiPrivacySanitizer
import com.azanahmed.cadreprep.feature.ai.data.AiPromptFactory
import com.azanahmed.cadreprep.feature.ai.data.AiRepositoryException
import com.azanahmed.cadreprep.feature.ai.data.AiResponseValidator
import com.azanahmed.cadreprep.feature.ai.data.AiUsageLimiter
import com.azanahmed.cadreprep.feature.ai.data.UsageGateResult
import com.azanahmed.cadreprep.feature.ai.domain.AiErrorKind
import com.azanahmed.cadreprep.feature.ai.domain.AiQuestionContext
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanFocusPreference
import com.azanahmed.cadreprep.feature.analytics.domain.AnalyticsOverview
import com.azanahmed.cadreprep.feature.analytics.domain.SubjectAnalytics
import com.azanahmed.cadreprep.feature.analytics.domain.WeakTopicItem
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiPolicyAndSchemaTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val createdContainers = mutableListOf<TestAppContainer>()

    @After
    fun tearDown() {
        createdContainers.forEach { it.close() }
        createdContainers.clear()
    }

    private fun createContainer(
        isDebug: Boolean = true,
        clock: FakeAppClock = FakeAppClock(1_760_000_000_000L),
    ): TestAppContainer {
        val dir = tempFolder.newFolder()
        return TestAppContainer(
            prefsFile = File(dir, "prefs_ai_unit.preferences_pb"),
            dbFile = null,
            isDebugContentAllowed = isDebug,
            clock = clock,
        ).also {
            createdContainers += it
            runBlocking {
                it.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
                it.preferencesRepository.acceptAiDataConsent(AiPolicyConstants.CURRENT_CONSENT_VERSION, clock.nowEpochMs())
            }
        }
    }

    private fun sampleQuestionContext(
        verificationStatus: VerificationStatus = VerificationStatus.VERIFIED,
        publicationStatus: PublicationStatus = PublicationStatus.PUBLISHED,
        isDev: Boolean = false,
    ) = AiQuestionContext(
        questionId = "q_unit_1",
        statement = "Which mountain peak is the second highest in the world?",
        options = listOf("A" to "K2", "B" to "Nanga Parbat", "C" to "Broad Peak", "D" to "Tirich Mir"),
        correctOptionId = "a",
        selectedOptionId = "b",
        explanation = "K2 (8,611 m) is the second-highest peak globally.",
        distractorExplanation = "Nanga Parbat is ninth highest.",
        subjectId = "pak_studies",
        subjectName = "Pakistan Studies",
        topicId = "pak_geo",
        topicName = "Geography",
        difficulty = Difficulty.EASY,
        sourceTitle = "Survey of Pakistan",
        sourceReference = "National Atlas",
        verificationStatus = verificationStatus,
        publicationStatus = publicationStatus,
        isDevelopmentSample = isDev,
    )

    @Test
    fun `model router policy enforces exact primary and fallback IDs and failover matrix`() = runBlocking {
        assertEquals("gemini-4-hydrogen", AiPolicyConstants.PRIMARY_MODEL_ID)
        assertEquals("gemini-3.5-flash-lite", AiPolicyConstants.FALLBACK_MODEL_ID)

        // True TimeoutCancellationException captured via withTimeout
        var capturedTimeout: TimeoutCancellationException? = null
        try {
            withTimeout(1L) {
                kotlinx.coroutines.delay(500L)
            }
        } catch (t: TimeoutCancellationException) {
            capturedTimeout = t
        }
        assertTrue(AiModelRouterPolicy.shouldFailoverToSecondary(capturedTimeout!!))
        assertEquals(AiErrorKind.TRANSIENT_UNAVAILABLE, AiModelRouterPolicy.classifyErrorKind(capturedTimeout))

        // Transient 5xx / overload -> failover = true
        assertTrue(AiModelRouterPolicy.shouldFailoverToSecondary(IllegalStateException("HTTP 503 Service Unavailable")))
        assertTrue(AiModelRouterPolicy.shouldFailoverToSecondary(IllegalStateException("504 Deadline Exceeded")))
        assertTrue(AiModelRouterPolicy.shouldFailoverToSecondary(IllegalStateException("Model overloaded under high demand")))

        // Non-failover errors -> failover = false
        assertFalse(AiModelRouterPolicy.shouldFailoverToSecondary(CancellationException("User cancelled")))
        assertFalse(AiModelRouterPolicy.shouldFailoverToSecondary(IllegalStateException("HTTP 429 Resource Exhausted")))
        assertFalse(AiModelRouterPolicy.shouldFailoverToSecondary(IllegalStateException("Quota exceeded for project")))
        assertFalse(AiModelRouterPolicy.shouldFailoverToSecondary(IllegalStateException("HTTP 400 Invalid Argument")))
        assertFalse(AiModelRouterPolicy.shouldFailoverToSecondary(IllegalStateException("HTTP 403 App Check token invalid")))
        assertFalse(AiModelRouterPolicy.shouldFailoverToSecondary(IllegalStateException("HTTP 401 unauthorized")))

        // Error classifications
        assertEquals(
            AiErrorKind.APP_CHECK_REJECTED,
            AiModelRouterPolicy.classifyErrorKind(IllegalStateException("403 App Check token rejected")),
        )
        assertEquals(
            AiErrorKind.QUOTA_EXCEEDED,
            AiModelRouterPolicy.classifyErrorKind(IllegalStateException("429 Too Many Requests")),
        )
        assertEquals(
            AiErrorKind.POLICY_BLOCKED,
            AiModelRouterPolicy.classifyErrorKind(AiPolicyBlockedException("Blocked")),
        )
    }

    @Test
    fun `privacy sanitizer redacts PII bounds input and enforces question eligibility`() {
        val noisy = "Check user@example.com CNIC 35202-1234567-1 and phone +92 300-1234567 " + "x".repeat(700)
        val sanitized = AiPrivacySanitizer.sanitizeUserInput(noisy)
        assertTrue(sanitized.length <= AiPolicyConstants.MAX_FOLLOW_UP_CHARS)
        val piiOnly = AiPrivacySanitizer.sanitizeUserInput("Mail candidate@test.pk, ID 35202-1234567-1, tel 0321-7654321")
        assertFalse("candidate@test.pk" in piiOnly)
        assertFalse("35202-1234567-1" in piiOnly)
        assertFalse("0321-7654321" in piiOnly)
        assertTrue("[redacted-email]" in piiOnly)
        assertTrue("[redacted-id]" in piiOnly)
        assertTrue("[redacted-phone]" in piiOnly)

        // Eligibility checks
        assertTrue(
            AiPrivacySanitizer.validateQuestionEligibilityForRemoteAi(
                sampleQuestionContext(VerificationStatus.VERIFIED, PublicationStatus.PUBLISHED, isDev = false),
                isDebugContentAllowed = false,
            ).isSuccess,
        )
        assertTrue(
            AiPrivacySanitizer.validateQuestionEligibilityForRemoteAi(
                sampleQuestionContext(VerificationStatus.DRAFT, PublicationStatus.UNPUBLISHED, isDev = true),
                isDebugContentAllowed = false,
            ).isFailure,
        )
        assertTrue(
            AiPrivacySanitizer.validateQuestionEligibilityForRemoteAi(
                sampleQuestionContext(VerificationStatus.DRAFT, PublicationStatus.UNPUBLISHED, isDev = true),
                isDebugContentAllowed = true,
            ).isSuccess,
        )
        assertTrue(
            AiPrivacySanitizer.validateQuestionEligibilityForRemoteAi(
                sampleQuestionContext(VerificationStatus.RETIRED, PublicationStatus.PUBLISHED, isDev = false),
                isDebugContentAllowed = true,
            ).isFailure,
        )
        assertTrue(
            AiPrivacySanitizer.validateQuestionEligibilityForRemoteAi(
                sampleQuestionContext(VerificationStatus.VERIFIED, PublicationStatus.ARCHIVED, isDev = false),
                isDebugContentAllowed = true,
            ).isFailure,
        )

        // Minimized study plan prompt excludes personal account identifiers
        val subjects = listOf(Subject("pak_studies", "Pakistan Studies", "Desc", 1, false, true))
        val topics = listOf(Topic("pak_geo", "pak_studies", "Geography", "Desc", 1, true))
        val overview = AnalyticsOverview(
            activeMistakesCount = 4,
            weakTopics = listOf(
                WeakTopicItem("pak_geo", "pak_studies", "Pakistan Studies", "Geography", 8, 6, 4, 50.0, 2),
            ),
            subjectStats = listOf(
                SubjectAnalytics("pak_studies", "Pakistan Studies", 1, 10, 8, 6, 4, 60.0, 4000L, 1_760_000_000_000L),
            ),
        )
        val minimized = AiPrivacySanitizer.buildMinimizedStudyPlanInput(
            overview = overview,
            subjects = subjects,
            topics = topics,
            selectedAuthorityShortNames = listOf("FPSC"),
            dailyQuestionTarget = 20,
            dailyMinutesBudget = 45,
            targetDays = 5,
            focusPreference = StudyPlanFocusPreference.WEAK_TOPICS_FIRST,
        )
        val prompt = AiPromptFactory.buildStudyPlanPrompt(minimized)
        assertTrue("pak_studies" in prompt)
        assertTrue("pak_geo" in prompt)
        assertFalse("alice" in prompt.lowercase())
        assertFalse("@" in prompt)
        assertFalse("uid" in prompt.lowercase())
    }

    @Test
    fun `usage limiter rejects duplicates enforces cooldown and resets daily cap across PKT midnight`() = runBlocking {
        // 2025-10-10 18:59:50 UTC = 2025-10-10 23:59:50 PKT
        val clock = FakeAppClock(currentEpochMs = 1_760_122_790_000L)
        val limiter = AiUsageLimiter(clock = clock, cooldownMs = 2_000L, dailyCap = 2)

        assertEquals(UsageGateResult.Allowed, limiter.tryAcquire("req_1"))
        // Duplicate in-flight
        assertTrue(limiter.tryAcquire("req_1") is UsageGateResult.RejectedDuplicate)
        limiter.release("req_1")

        // Cooldown before 2000ms
        clock.advanceBy(500L)
        assertTrue(limiter.tryAcquire("req_2") is UsageGateResult.RejectedCooldown)

        // Past cooldown -> allowed (hits cap of 2)
        clock.advanceBy(2_000L)
        assertEquals(UsageGateResult.Allowed, limiter.tryAcquire("req_2"))
        limiter.release("req_2")

        // Exceeds daily cap of 2
        clock.advanceBy(3_000L)
        assertTrue(limiter.tryAcquire("req_3") is UsageGateResult.RejectedDailyCap)

        // Advance past PKT midnight (+15s) -> daily count resets
        clock.advanceBy(15_000L)
        assertEquals(UsageGateResult.Allowed, limiter.tryAcquire("req_4"))
        limiter.release("req_4")
        assertEquals(1, limiter.currentDailyUsageCount())
    }

    @Test
    fun `study plan validator retries once on bad output and never overwrites user daily goal`() = runBlocking {
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createContainer(isDebug = false, clock = clock)
        val subjects = listOf(
            Subject("pak_studies", "Pakistan Studies", "Desc", 1, false, true),
            Subject("english", "English", "Desc", 2, false, true),
        )
        val topics = listOf(
            Topic("pak_geo", "pak_studies", "Geography", "Desc", 1, true),
            Topic("eng_grammar", "english", "Grammar", "Desc", 1, true),
        )
        val overview = AnalyticsOverview(activeMistakesCount = 3)

        // Attempt 1 returns invalid topicId, Attempt 2 (controlled repair retry) returns valid JSON
        container.fakeAiTutorGateway.jsonResponsesQueue.addLast(
            Result.success(
                AiGatewayJsonResult(
                    jsonText = """
                        {
                          "planTitle": "Bad Plan",
                          "summary": "Uses invented topic",
                          "dailyMinutesTarget": 45,
                          "cautionNote": "Caution",
                          "days": [
                            {
                              "dayNumber": 1,
                              "dayLabel": "Day 1",
                              "focusTitle": "Bad Topic",
                              "actionType": "PRACTICE_TOPIC",
                              "subjectId": "pak_studies",
                              "topicId": "invented_topic_999",
                              "estimatedMinutes": 30,
                              "recommendedQuestions": 15,
                              "rationale": "Test validation"
                            }
                          ]
                        }
                    """.trimIndent(),
                    modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                ),
            ),
        )
        container.fakeAiTutorGateway.jsonResponsesQueue.addLast(
            Result.success(
                AiGatewayJsonResult(
                    jsonText = """
                        {
                          "planTitle": "Valid Repaired Plan",
                          "summary": "Repaired to match real local taxonomy IDs.",
                          "dailyMinutesTarget": 45,
                          "cautionNote": "AI-suggested schedule.",
                          "days": [
                            {
                              "dayNumber": 1,
                              "dayLabel": "Day 1",
                              "focusTitle": "Practice Pakistan Geography",
                              "actionType": "PRACTICE_TOPIC",
                              "subjectId": "pak_studies",
                              "topicId": "pak_geo",
                              "estimatedMinutes": 35,
                              "recommendedQuestions": 15,
                              "rationale": "Builds core geography retention."
                            }
                          ]
                        }
                    """.trimIndent(),
                    modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                ),
            ),
        )

        val repairedResult = container.generateAiStudyPlanUseCase(
            overview = overview,
            subjects = subjects,
            topics = topics,
            selectedAuthorityShortNames = listOf("FPSC"),
            dailyQuestionTarget = 20,
            dailyMinutesBudget = 45,
            targetDays = 3,
            focusPreference = StudyPlanFocusPreference.BALANCED_SEVEN_DAY,
        )
        assertTrue("Expected repair retry to succeed", repairedResult.isSuccess)
        assertEquals(2, container.fakeAiTutorGateway.recordedJsonRequests.size)
        val draft = repairedResult.getOrThrow()
        assertEquals("Valid Repaired Plan", draft.planTitle)

        // Saving draft locally never overwrites dailyQuestionTarget (20)
        container.manageSavedAiArtifactsUseCase.saveStudyPlan(draft)
        assertEquals(20, container.preferencesRepository.userPreferences.first().dailyQuestionTarget)

        // Rejects mismatched subject/topic, extreme minutes, fabricated weightage, and fails cleanly after max 1 retry
        val mismatchResult = AiResponseValidator.parseAndValidateStudyPlan(
            rawJson = """
                {
                  "planTitle": "Mismatch",
                  "summary": "Focuses on official FPSC weightage 40% guaranteed",
                  "dailyMinutesTarget": 45,
                  "cautionNote": "Caution",
                  "days": [
                    {
                      "dayNumber": 1,
                      "dayLabel": "Day 1",
                      "focusTitle": "Mismatch",
                      "actionType": "PRACTICE_TOPIC",
                      "subjectId": "english",
                      "topicId": "pak_geo",
                      "estimatedMinutes": 300,
                      "recommendedQuestions": 15,
                      "rationale": "Bad"
                    }
                  ]
                }
            """.trimIndent(),
            modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
            validSubjectIds = setOf("pak_studies", "english"),
            validTopicIds = setOf("pak_geo", "eng_grammar"),
            topicToSubjectMap = mapOf("pak_geo" to "pak_studies", "eng_grammar" to "english"),
            expectedMaxDays = 3,
        )
        assertTrue(mismatchResult.isFailure)

        // Two bad outputs in a row fail cleanly with INVALID_STRUCTURED_RESPONSE without looping
        container.fakeAiTutorGateway.jsonResponsesQueue.addLast(Result.success(AiGatewayJsonResult("not json", AiPolicyConstants.PRIMARY_MODEL_ID)))
        container.fakeAiTutorGateway.jsonResponsesQueue.addLast(Result.success(AiGatewayJsonResult("still not json", AiPolicyConstants.PRIMARY_MODEL_ID)))
        val doubleFailure = container.generateAiStudyPlanUseCase(
            overview = overview,
            subjects = subjects,
            topics = topics,
            selectedAuthorityShortNames = listOf("FPSC"),
            dailyQuestionTarget = 20,
            dailyMinutesBudget = 45,
            targetDays = 3,
            focusPreference = StudyPlanFocusPreference.BALANCED_SEVEN_DAY,
        )
        assertTrue(doubleFailure.isFailure)
        val failure = (doubleFailure.exceptionOrNull() as AiRepositoryException).failure
        assertEquals(AiErrorKind.INVALID_STRUCTURED_RESPONSE, failure.kind)
        assertEquals(4, container.fakeAiTutorGateway.recordedJsonRequests.size)
    }
}
