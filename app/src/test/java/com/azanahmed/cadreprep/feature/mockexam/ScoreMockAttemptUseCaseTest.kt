package com.azanahmed.cadreprep.feature.mockexam

import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.model.QuestionOption
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptAnswer
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptDetail
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptQuestion
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptSection
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamAttempt
import com.azanahmed.cadreprep.feature.mockexam.domain.MockPassStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.ScoreMockAttemptUseCase
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoreMockAttemptUseCaseTest {

    private val useCase = ScoreMockAttemptUseCase()

    private fun buildQuestion(id: String, correctOption: String = "a"): Question = Question(
        questionId = id,
        statement = "Question $id",
        options = listOf(
            QuestionOption("a", id, "A", "Opt A", 0),
            QuestionOption("b", id, "B", "Opt B", 1),
            QuestionOption("c", id, "C", "Opt C", 2),
            QuestionOption("d", id, "D", "Opt D", 3),
        ),
        correctOptionId = correctOption,
        explanation = "Explanation $id",
        distractorExplanation = "Distractor $id",
        subjectId = "pak_studies",
        topicId = "pak_geo",
        difficulty = Difficulty.MEDIUM,
        language = "en",
        sourceReference = "Ref",
        sourceTitle = "Source",
        sourceLocation = null,
        verificationStatus = VerificationStatus.VERIFIED,
        publicationStatus = PublicationStatus.PUBLISHED,
        contentVersion = 1,
        createdAtEpochMs = 1_000L,
        lastVerifiedAtEpochMs = 1_000L,
        effectiveDateEpochMs = null,
        publishedAtEpochMs = null,
        reviewDueAtEpochMs = null,
        packId = "test_pack",
        normalizedStemHash = "hash_$id",
    )

    private fun buildAttempt(
        totalQuestions: Int,
        pos: String = "1.00",
        neg: String = "0.25",
        passingPct: String? = null,
    ): MockExamAttempt = MockExamAttempt(
        attemptId = "att_1",
        blueprintId = "bp_1",
        blueprintType = MockBlueprintType.CUSTOM_SIMULATION,
        verificationStatus = MockBlueprintVerificationStatus.UNVERIFIED,
        examId = null,
        authorityId = "fpsc",
        title = "Scoring Test",
        durationSeconds = 1800,
        totalQuestions = totalQuestions,
        defaultPositiveMarks = BigDecimal(pos),
        defaultNegativeMarks = BigDecimal(neg),
        unattemptedMarks = BigDecimal.ZERO,
        passingPercentage = passingPct?.let(::BigDecimal),
        allowPauseExit = true,
        sectionLocked = false,
        authoritativeSourceSummary = null,
        status = MockAttemptStatus.IN_PROGRESS,
        currentQuestionIndex = 0,
        startedAtEpochMs = 1_000L,
        startedElapsedRealtimeMs = 1_000L,
        startedBootCount = 1,
        deadlineEpochMs = 1_801_000L,
        lastKnownRemainingMs = 900_000L,
        lastUpdatedElapsedRealtimeMs = 901_000L,
        lastUpdatedEpochMs = 901_000L,
        submittedAtEpochMs = null,
        timeUsedSeconds = 900,
        clockAnomalyDetected = false,
        clockAnomalyReason = null,
        isDevelopmentSimulation = false,
        rawScore = null,
        maxScore = null,
        percentageScore = null,
        correctCount = 0,
        incorrectCount = 0,
        unansweredCount = totalQuestions,
        createdAtEpochMs = 1_000L,
    )

    @Test
    fun `standard negative marking computes exact BigDecimal net score and accuracy`() {
        val sections = listOf(
            MockAttemptSection("sec_1", 0, "General", 10, BigDecimal("1.00"), BigDecimal("0.25"), BigDecimal.ZERO),
        )
        // 6 correct (+6.00), 2 incorrect (-0.50), 2 unanswered (0) => 5.50 / 10.00 = 55.00%, accuracy = 6/8 = 75.00%
        val questions = (0 until 10).map { idx ->
            val qId = "q_$idx"
            val selected = when {
                idx < 6 -> "a"
                idx < 8 -> "b"
                else -> null
            }
            MockAttemptQuestion(
                orderIndex = idx,
                sectionIndex = 0,
                sectionTitle = "General",
                question = buildQuestion(qId),
                answer = MockAttemptAnswer("att_1", qId, selected, idx == 7 || idx == 9, idx <= 8, 5_000L, 2_000L),
                isBookmarked = false,
            )
        }

        val result = useCase(MockAttemptDetail(buildAttempt(10, passingPct = "50.00"), sections, questions))
        assertEquals(6, result.correctCount)
        assertEquals(2, result.incorrectCount)
        assertEquals(2, result.unansweredCount)
        assertEquals(8, result.answeredCount)
        assertEquals(2, result.markedForReviewCount)
        assertEquals(BigDecimal("6.00"), result.positiveMarksEarned)
        assertEquals(BigDecimal("0.50"), result.negativeMarksDeducted)
        assertEquals(BigDecimal("5.50"), result.netScore)
        assertEquals(BigDecimal("10.00"), result.maxScore)
        assertEquals(BigDecimal("55.00"), result.overallPercentage)
        assertEquals(BigDecimal("75.00"), result.attemptedAccuracyPercentage)
        assertEquals(MockPassStatus.PASSED, result.passStatus)
    }

    @Test
    fun `fractional marks and section specific rules score accurately without float drift`() {
        val sections = listOf(
            MockAttemptSection("sec_a", 0, "English", 4, BigDecimal("1.50"), BigDecimal("0.33"), BigDecimal.ZERO),
            MockAttemptSection("sec_b", 1, "Law", 2, BigDecimal("2.00"), BigDecimal.ZERO, BigDecimal.ZERO),
        )
        // Sec A: 3 correct (+4.50), 1 wrong (-0.33) -> +4.17 / 6.00
        // Sec B: 1 correct (+2.00), 1 wrong (0) -> +2.00 / 4.00
        // Total: +6.17 / 10.00 => 61.70%, passing 65.00 => FAILED
        val questions = (0 until 6).map { idx ->
            val qId = "q_$idx"
            val secIdx = if (idx < 4) 0 else 1
            val selected = if (idx == 3 || idx == 5) "b" else "a"
            MockAttemptQuestion(
                orderIndex = idx,
                sectionIndex = secIdx,
                sectionTitle = sections[secIdx].title,
                question = buildQuestion(qId),
                answer = MockAttemptAnswer("att_1", qId, selected, false, true, 1_000L, 2_000L),
                isBookmarked = false,
            )
        }

        val result = useCase(MockAttemptDetail(buildAttempt(6, passingPct = "65.00"), sections, questions))
        assertEquals(BigDecimal("6.50"), result.positiveMarksEarned)
        assertEquals(BigDecimal("0.33"), result.negativeMarksDeducted)
        assertEquals(BigDecimal("6.17"), result.netScore)
        assertEquals(BigDecimal("10.00"), result.maxScore)
        assertEquals(BigDecimal("61.70"), result.overallPercentage)
        assertEquals(MockPassStatus.FAILED, result.passStatus)
        assertEquals(2, result.sectionScores.size)
        assertEquals(BigDecimal("4.17"), result.sectionScores[0].netScore)
        assertEquals(BigDecimal("2.00"), result.sectionScores[1].netScore)
    }

    @Test
    fun `negative net score is preserved honestly and zero attempted yields null accuracy`() {
        val sections = listOf(
            MockAttemptSection("sec_1", 0, "All Wrong", 4, BigDecimal("1.00"), BigDecimal("0.50"), BigDecimal.ZERO),
        )
        val allWrongQuestions = (0 until 4).map { idx ->
            val qId = "q_w_$idx"
            MockAttemptQuestion(
                orderIndex = idx,
                sectionIndex = 0,
                sectionTitle = "All Wrong",
                question = buildQuestion(qId),
                answer = MockAttemptAnswer("att_1", qId, "b", false, true, 1_000L, 2_000L),
                isBookmarked = false,
            )
        }

        val negativeResult = useCase(MockAttemptDetail(buildAttempt(4, neg = "0.50"), sections, allWrongQuestions))
        assertEquals(BigDecimal("-2.00"), negativeResult.netScore)
        assertEquals(BigDecimal("-50.00"), negativeResult.overallPercentage)
        assertEquals(BigDecimal("0.00"), negativeResult.attemptedAccuracyPercentage)
        assertEquals(MockPassStatus.NOT_CONFIGURED, negativeResult.passStatus)

        val zeroAttemptedQuestions = (0 until 4).map { idx ->
            MockAttemptQuestion(
                orderIndex = idx,
                sectionIndex = 0,
                sectionTitle = "All Wrong",
                question = buildQuestion("q_u_$idx"),
                answer = null,
                isBookmarked = false,
            )
        }
        val zeroResult = useCase(MockAttemptDetail(buildAttempt(4), sections, zeroAttemptedQuestions))
        assertEquals(BigDecimal("0.00"), zeroResult.netScore)
        assertEquals(0, zeroResult.answeredCount)
        assertNull(zeroResult.attemptedAccuracyPercentage)
    }
}
