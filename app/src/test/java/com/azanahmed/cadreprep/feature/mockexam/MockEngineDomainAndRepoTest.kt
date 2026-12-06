package com.azanahmed.cadreprep.feature.mockexam

import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintEntity
import com.azanahmed.cadreprep.core.database.entity.MockSectionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.BlueprintValidationResult
import com.azanahmed.cadreprep.feature.mockexam.domain.ClockAnomalyType
import com.azanahmed.cadreprep.feature.mockexam.domain.ClockRecoveryPolicy
import com.azanahmed.cadreprep.feature.mockexam.domain.CustomMockConfig
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAuthoritativeSource
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintPublicationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintValidator
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamBlueprint
import com.azanahmed.cadreprep.feature.mockexam.domain.MockPaletteState
import com.azanahmed.cadreprep.feature.mockexam.domain.MockSectionBlueprint
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MockEngineDomainAndRepoTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val containers = mutableListOf<TestAppContainer>()

    @After
    fun tearDown() {
        containers.forEach { it.close() }
        containers.clear()
    }

    private fun createContainer(
        isDebug: Boolean = true,
        clock: FakeAppClock = FakeAppClock(),
    ): TestAppContainer = TestAppContainer(
        prefsFile = File(tempFolder.newFolder(), "prefs.preferences_pb"),
        isDebugContentAllowed = isDebug,
        clock = clock,
    ).also { containers += it }

    @Test
    fun `blueprint validator rejects mismatched sections negative durations and uncited official patterns`() {
        val validator = MockBlueprintValidator()
        val unverifiedOfficial = MockExamBlueprint(
            blueprintId = "bp_invalid_official",
            examId = "fpsc_one_paper",
            authorityId = "fpsc",
            title = "Invalid Official",
            description = "Missing source and mismatched sections",
            blueprintType = MockBlueprintType.OFFICIAL_VERIFIED,
            verificationStatus = MockBlueprintVerificationStatus.UNVERIFIED,
            publicationStatus = MockBlueprintPublicationStatus.PUBLISHED,
            durationSeconds = 0,
            totalQuestions = 100,
            defaultPositiveMarks = BigDecimal.ONE,
            defaultNegativeMarks = BigDecimal("-0.25"),
            instructionsText = "",
            sources = emptyList(),
            sections = listOf(
                MockSectionBlueprint(
                    sectionId = "s1",
                    orderIndex = 0,
                    title = "Part 1",
                    questionCount = 50,
                    positiveMarks = BigDecimal.ONE,
                    negativeMarks = BigDecimal("0.25"),
                ),
            ),
        )
        val result = validator.validateBlueprint(unverifiedOfficial, availableUniqueQuestionCount = 40)
        assertTrue(result is BlueprintValidationResult.Invalid)
        val reasons = (result as BlueprintValidationResult.Invalid).reasons
        assertTrue(reasons.any { it.contains("authoritative source", ignoreCase = true) })
        assertTrue(reasons.any { it.contains("section question counts", ignoreCase = true) })
        assertTrue(reasons.any { it.contains("Duration must be") })
        assertTrue(reasons.any { it.contains("at least 1 question") || it.contains("unique questions") })

        val validOfficial = unverifiedOfficial.copy(
            verificationStatus = MockBlueprintVerificationStatus.VERIFIED,
            durationSeconds = 3600,
            totalQuestions = 50,
            defaultNegativeMarks = BigDecimal("0.25"),
            instructionsText = "Read carefully.",
            sources = listOf(
                MockAuthoritativeSource(
                    sourceId = "src_1",
                    sourceTitle = "Official Syllabus Notice",
                    issuingAuthority = "FPSC",
                    officialUrl = "https://www.fpsc.gov.pk/",
                    documentSection = "Sec 4",
                    verificationDateEpochMs = 1_760_000_000_000L,
                    applicableExamNote = "General Recruitment",
                ),
            ),
        )
        assertEquals(BlueprintValidationResult.Valid, validator.validateBlueprint(validOfficial, availableUniqueQuestionCount = 120))
    }

    @Test
    fun `clock recovery detects backward and forward tampering, clamps reboot fallback, and never grants extra time`() = runBlocking {
        val clock = FakeAppClock(currentEpochMs = 1_760_000_000_000L, currentElapsedMs = 50_000L, currentBootCount = 3)
        val container = createContainer(isDebug = true, clock = clock)
        val bp = container.mockBlueprintRepository.saveCustomBlueprint(
            CustomMockConfig(
                title = "Timer Integrity Test",
                durationMinutes = 20, // 1,200,000 ms
                questionCount = 10,
                positiveMarks = BigDecimal("1.00"),
                negativeMarks = BigDecimal("0.25"),
            ),
        ).getOrThrow()

        val attempt = container.startMockAttemptUseCase.startBlueprint(bp.blueprintId).getOrThrow()
        assertEquals(MockAttemptStatus.IN_PROGRESS, attempt.status)
        assertEquals(1_200_000L, attempt.lastKnownRemainingMs)

        // Advance 3 minutes normally -> 17m left
        clock.advanceBy(180_000L)
        container.mockAttemptRepository.checkpointTimer(attempt.attemptId)
        val after3Min = container.mockAttemptRepository.observeAttemptDetail(attempt.attemptId).first()!!.attempt
        assertEquals(1_020_000L, after3Min.lastKnownRemainingMs)

        // User turns wall clock BACKWARD by 2 hours while monotonic clock moves +60s -> must still have 16m left and warn!
        clock.currentEpochMs -= 7_200_000L
        clock.currentElapsedMs += 60_000L
        val backwardRecovery = container.getRemainingTimeUseCase(after3Min)
        assertEquals(ClockAnomalyType.CLOCK_MOVED_BACKWARD, backwardRecovery.anomalyType)
        assertEquals(960_000L, backwardRecovery.remainingMs)
        assertFalse(backwardRecovery.isExpired)

        // User turns wall clock FORWARD by 1 hour while monotonic only moves +30s -> monotonic wins (15m30s left)
        clock.currentEpochMs += 10_800_000L
        clock.currentElapsedMs += 30_000L
        val forwardRecovery = container.getRemainingTimeUseCase(after3Min)
        assertEquals(ClockAnomalyType.CLOCK_MOVED_FORWARD, forwardRecovery.anomalyType)
        assertEquals(930_000L, forwardRecovery.remainingMs)

        // Checkpoint with normal epoch again then simulate device reboot with wall-clock shifted back below checkpoint
        clock.currentEpochMs = 1_760_000_270_000L
        val resCp = container.mockAttemptRepository.checkpointTimer(attempt.attemptId).getOrThrow()
        assertEquals(930_000L, resCp.remainingMs)
        val reloaded = container.mockAttemptRepository.observeAttemptDetail(attempt.attemptId).first()!!.attempt

        // Simulate reboot where wall clock went backward by 60s and new uptime is 10s -> clamped below lastKnownRemainingMs (930s - 10s = 920s)
        clock.simulateReboot(offlineDurationMs = -60_000L, newUptimeMs = 10_000L)
        val rebootBackward = container.getRemainingTimeUseCase(reloaded)
        assertEquals(ClockAnomalyType.CLOCK_MOVED_BACKWARD, rebootBackward.anomalyType)
        assertEquals(920_000L, rebootBackward.remainingMs)

        // Simulate reboot with normal wall-clock advance past remaining time -> expires!
        clock.currentEpochMs = reloaded.deadlineEpochMs!! + 5_000L
        val policy = ClockRecoveryPolicy()
        val expiredRecovery = policy.evaluateRemainingTime(
            attempt = reloaded,
            nowEpochMs = clock.nowEpochMs(),
            nowElapsedRealtimeMs = clock.elapsedRealtimeMs(),
            nowBootCount = clock.bootCount(),
        )
        assertTrue(expiredRecovery.isExpired)
        assertEquals(0L, expiredRecovery.remainingMs)

        // Finalizing expired attempt is idempotent and locks edits
        val firstAuto = container.autoSubmitExpiredAttemptUseCase(attempt.attemptId).getOrThrow()
        assertEquals(MockAttemptStatus.AUTO_SUBMITTED, firstAuto.status)
        val secondAuto = container.autoSubmitExpiredAttemptUseCase(attempt.attemptId).getOrThrow()
        assertEquals(MockAttemptStatus.AUTO_SUBMITTED, secondAuto.status)

        val lockedEdit = container.mockAttemptRepository.saveAnswer(
            attemptId = attempt.attemptId,
            questionId = container.mockAttemptRepository.observeAttemptDetail(attempt.attemptId).first()!!.questions.first().question.questionId,
            selectedOptionId = "a",
            currentQuestionIndex = 0,
            answeringDurationDeltaMs = 1_000L,
        )
        assertTrue("Post-submission edits must be rejected", lockedEdit.isFailure)
    }

    @Test
    fun `clearAnswer preserves markForReview, sampling avoids duplicates across sections, and snapshots remain immutable`() = runBlocking {
        val clock = FakeAppClock()
        val container = createContainer(isDebug = true, clock = clock)
        container.seedImporter.ensureSeeded()

        // Create a verified blueprint with 2 sections covering Pakistan Studies (6 Qs) and English (4 Qs)
        val bpId = "bp_multi_sec_immutable"
        container.database.mockExamDao().saveFullBlueprint(
            blueprint = MockBlueprintEntity(
                blueprintId = bpId,
                examId = "fpsc_general_recruitment",
                authorityId = "fpsc",
                title = "Multi Section Mock",
                description = "Two section test",
                blueprintType = MockBlueprintType.CUSTOM_SIMULATION,
                verificationStatus = MockBlueprintVerificationStatus.UNVERIFIED,
                publicationStatus = MockBlueprintPublicationStatus.PUBLISHED,
                durationSeconds = 900,
                totalQuestions = 10,
                defaultPositiveMarks = "2.00",
                defaultNegativeMarks = "0.50",
                unattemptedMarks = "0",
                passingPercentage = "40.00",
                allowPauseExit = true,
                allowSectionJumping = true,
                sectionLocked = false,
                shuffleQuestions = true,
                instructionsText = "Instructions",
                contentVersion = 1,
                createdAtEpochMs = clock.nowEpochMs(),
                updatedAtEpochMs = clock.nowEpochMs(),
            ),
            sources = emptyList(),
            sections = listOf(
                MockSectionEntity("sec_pak", bpId, 0, "Pakistan Studies", 6, "2.00", "0.50", "0", null, "pak_studies", null, null, null),
                MockSectionEntity("sec_eng", bpId, 1, "English Grammar", 4, "1.00", "0.00", "0", null, "eng_grammar", null, null, null),
            ),
        )

        val attempt = container.startMockAttemptUseCase.startBlueprint(bpId).getOrThrow()
        val detail = container.mockAttemptRepository.observeAttemptDetail(attempt.attemptId).first()!!

        // Ensure zero duplicate question IDs across the 2 sections
        val uniqueQuestionIds = detail.questions.map { it.question.questionId }.toSet()
        assertEquals(10, uniqueQuestionIds.size)

        // Mutate the source blueprint and section marks AFTER attempt started
        container.database.mockExamDao().saveFullBlueprint(
            blueprint = MockBlueprintEntity(
                blueprintId = bpId,
                examId = "fpsc_general_recruitment",
                authorityId = "fpsc",
                title = "MUTATED BLUEPRINT",
                description = "Changed",
                blueprintType = MockBlueprintType.CUSTOM_SIMULATION,
                verificationStatus = MockBlueprintVerificationStatus.UNVERIFIED,
                publicationStatus = MockBlueprintPublicationStatus.PUBLISHED,
                durationSeconds = 60,
                totalQuestions = 2,
                defaultPositiveMarks = "99.00",
                defaultNegativeMarks = "99.00",
                unattemptedMarks = "0",
                passingPercentage = "95.00",
                allowPauseExit = false,
                allowSectionJumping = false,
                sectionLocked = true,
                shuffleQuestions = false,
                instructionsText = "Changed",
                contentVersion = 2,
                createdAtEpochMs = clock.nowEpochMs(),
                updatedAtEpochMs = clock.nowEpochMs() + 5_000L,
            ),
            sources = emptyList(),
            sections = listOf(
                MockSectionEntity("sec_pak", bpId, 0, "Mutated Sec", 2, "99.00", "99.00", "0", null, "pak_studies", null, null, null),
            ),
        )

        // Verify attempt snapshot did NOT change!
        val q0 = detail.questions.first()
        container.mockAttemptRepository.saveAnswer(attempt.attemptId, q0.question.questionId, q0.question.correctOptionId, 0, 1_000L).getOrThrow()
        container.mockAttemptRepository.toggleMarkForReview(attempt.attemptId, q0.question.questionId, 0).getOrThrow()

        val afterAnswerAndMark = container.mockAttemptRepository.observeAttemptDetail(attempt.attemptId).first()!!
        assertEquals("Multi Section Mock", afterAnswerAndMark.attempt.title)
        assertEquals(BigDecimal("2.00"), afterAnswerAndMark.sections[0].positiveMarks)
        assertEquals(MockPaletteState.ANSWERED_AND_MARKED, afterAnswerAndMark.questions[0].paletteState)

        // Clear answer must keep isMarkedForReview == true!
        container.mockAttemptRepository.clearAnswer(attempt.attemptId, q0.question.questionId, 0).getOrThrow()
        val afterClear = container.mockAttemptRepository.observeAttemptDetail(attempt.attemptId).first()!!
        assertNull(afterClear.questions[0].answer?.selectedOptionId)
        assertTrue(afterClear.questions[0].answer!!.isMarkedForReview)
        assertEquals(MockPaletteState.MARKED, afterClear.questions[0].paletteState)

        // Answer Q0 correctly again and submit -> scores with snapshotted +2.00, not mutated 99.00!
        container.mockAttemptRepository.saveAnswer(attempt.attemptId, q0.question.questionId, q0.question.correctOptionId, 0, 1_000L).getOrThrow()
        val scored = container.mockAttemptRepository.submitAttempt(attempt.attemptId, isAutoSubmit = false).getOrThrow()
        assertEquals(BigDecimal("2.00"), scored.netScore)
        assertEquals(BigDecimal("16.00"), scored.maxScore) // 6*2 + 4*1 = 16.00
    }

    @Test
    fun `release content isolation blocks dev questions in mock generation`() = runBlocking {
        val container = createContainer(isDebug = false)
        container.seedImporter.ensureSeeded()

        val count = container.mockBlueprintRepository.getEligibleQuestionCountForCustom(
            CustomMockConfig(
                title = "Release Check",
                durationMinutes = 30,
                questionCount = 20,
                positiveMarks = BigDecimal.ONE,
                negativeMarks = BigDecimal("0.25"),
            ),
        )
        assertEquals(0, count)

        val saveResult = container.mockBlueprintRepository.saveCustomBlueprint(
            CustomMockConfig(
                title = "Release Blocked",
                durationMinutes = 30,
                questionCount = 20,
                positiveMarks = BigDecimal.ONE,
                negativeMarks = BigDecimal("0.25"),
            ),
        )
        assertTrue(saveResult.isFailure)

        // Inserting one VERIFIED & PUBLISHED question only allows 1 question (not 20)
        val subjects = container.database.catalogDao().getActiveSubjects()
        val topic = container.database.catalogDao().getAllActiveTopics().first { it.subjectId == subjects.first().subjectId }
        val qId = "rel_verified_1"
        val statement = "Official verified release question for mock isolation check?"
        container.database.questionDao().upsertQuestionPackBatch(
            questions = listOf(
                QuestionEntity(
                    questionId = qId,
                    statement = statement,
                    correctOptionId = "a",
                    explanation = "Verified",
                    distractorExplanation = "Verified",
                    subjectId = subjects.first().subjectId,
                    topicId = topic.topicId,
                    difficulty = Difficulty.EASY,
                    language = "en",
                    sourceReference = "Federal Source",
                    sourceTitle = "Official Handbook",
                    sourceLocation = "Ch 1",
                    verificationStatus = VerificationStatus.VERIFIED,
                    publicationStatus = PublicationStatus.PUBLISHED,
                    contentVersion = 1,
                    createdAtEpochMs = 1_760_000_000_000L,
                    lastVerifiedAtEpochMs = 1_760_000_000_000L,
                    effectiveDateEpochMs = null,
                    publishedAtEpochMs = null,
                    reviewDueAtEpochMs = null,
                    packId = "rel_pack",
                    normalizedStemHash = SeedImporter.normalizedStemSha256(statement),
                ),
            ),
            options = listOf(
                QuestionOptionEntity(qId, "a", "A", "Yes", 0),
                QuestionOptionEntity(qId, "b", "B", "No", 1),
            ),
            examLinks = emptyList(),
        )

        val verifiedCount = container.mockBlueprintRepository.getEligibleQuestionCountForCustom(
            CustomMockConfig(
                title = "Release Check",
                durationMinutes = 30,
                questionCount = 1,
                positiveMarks = BigDecimal.ONE,
                negativeMarks = BigDecimal.ZERO,
            ),
        )
        assertEquals(1, verifiedCount)
    }
}
