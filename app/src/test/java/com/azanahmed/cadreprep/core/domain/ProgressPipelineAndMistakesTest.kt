package com.azanahmed.cadreprep.core.domain

import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.database.repository.QuestionAttemptInput
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSetupConfig
import com.azanahmed.cadreprep.feature.mockexam.domain.CustomMockConfig
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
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
class ProgressPipelineAndMistakesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val containers = mutableListOf<TestAppContainer>()

    @After
    fun tearDown() {
        containers.forEach { it.close() }
        containers.clear()
    }

    private fun createContainer(
        clock: FakeAppClock = FakeAppClock(1_760_000_000_000L),
        isDebug: Boolean = true,
    ): TestAppContainer = TestAppContainer(
        prefsFile = File(tempFolder.newFolder(), "prefs.preferences_pb"),
        isDebugContentAllowed = isDebug,
        clock = clock,
    ).also { containers += it }

    @Test
    fun `user progress reducer enforces 2-consecutive-correct-in-revision mastery and ignores normal practice recovery`() {
        val baseTime = 1_760_000_000_000L
        val qId = "q_1"
        fun event(
            id: String,
            sourceType: AttemptSourceType,
            correct: Boolean,
            revision: Boolean,
            offsetMs: Long,
        ) = QuestionAttemptEventEntity(
            eventId = id,
            sourceType = sourceType,
            sourceId = id,
            questionId = qId,
            subjectId = "pak_studies",
            topicId = "pak_geo",
            difficulty = com.azanahmed.cadreprep.core.model.Difficulty.EASY,
            selectedOptionId = if (correct) "a" else "b",
            isCorrect = correct,
            answeringDurationMs = 4_000L,
            answeredAtEpochMs = baseTime + offsetMs,
            karachiDateKey = "2025-10-09",
            isMistakeRevision = revision,
            isDevelopmentContent = false,
            verificationStatusSnapshot = com.azanahmed.cadreprep.core.model.VerificationStatus.VERIFIED,
            publicationStatusSnapshot = com.azanahmed.cadreprep.core.model.PublicationStatus.PUBLISHED,
        )

        // 1. Initial wrong answer captures mistake
        val afterWrong = UserProgressReducer.reduce(
            qId,
            listOf(event("e1", AttemptSourceType.PRACTICE, correct = false, revision = false, offsetMs = 1_000L)),
        )!!
        assertTrue(afterWrong.needsRevision)
        assertEquals(0, afterWrong.consecutiveCorrectRevision)
        assertEquals(baseTime + 1_000L, afterWrong.lastIncorrectAtEpochMs)
        assertNull(afterWrong.masteredAtEpochMs)

        // 2. Answering right in normal PRACTICE, MOCK, or DAILY_CHALLENGE does NOT clear needsRevision
        val afterNormalRight = UserProgressReducer.reduce(
            qId,
            listOf(
                event("e1", AttemptSourceType.PRACTICE, correct = false, revision = false, offsetMs = 1_000L),
                event("e2", AttemptSourceType.PRACTICE, correct = true, revision = false, offsetMs = 2_000L),
                event("e3", AttemptSourceType.MOCK, correct = true, revision = false, offsetMs = 3_000L),
                event("e4", AttemptSourceType.DAILY_CHALLENGE, correct = true, revision = false, offsetMs = 4_000L),
            ),
        )!!
        assertTrue(afterNormalRight.needsRevision)
        assertEquals(0, afterNormalRight.consecutiveCorrectRevision)
        assertNull(afterNormalRight.masteredAtEpochMs)

        // 3. First correct in revision -> streak 1, still needsRevision
        val afterRev1 = UserProgressReducer.reduce(
            qId,
            listOf(
                event("e1", AttemptSourceType.PRACTICE, correct = false, revision = false, offsetMs = 1_000L),
                event("e5", AttemptSourceType.PRACTICE, correct = true, revision = true, offsetMs = 5_000L),
            ),
        )!!
        assertTrue(afterRev1.needsRevision)
        assertEquals(1, afterRev1.consecutiveCorrectRevision)

        // 4. Miss in revision resets streak back to 0
        val afterRevMiss = UserProgressReducer.reduce(
            qId,
            listOf(
                event("e1", AttemptSourceType.PRACTICE, correct = false, revision = false, offsetMs = 1_000L),
                event("e5", AttemptSourceType.PRACTICE, correct = true, revision = true, offsetMs = 5_000L),
                event("e6", AttemptSourceType.PRACTICE, correct = false, revision = true, offsetMs = 6_000L),
            ),
        )!!
        assertTrue(afterRevMiss.needsRevision)
        assertEquals(0, afterRevMiss.consecutiveCorrectRevision)
        assertEquals(baseTime + 6_000L, afterRevMiss.lastIncorrectAtEpochMs)

        // 5. Two consecutive correct answers in revision -> Mastered!
        val afterMastered = UserProgressReducer.reduce(
            qId,
            listOf(
                event("e1", AttemptSourceType.PRACTICE, correct = false, revision = false, offsetMs = 1_000L),
                event("e5", AttemptSourceType.PRACTICE, correct = true, revision = true, offsetMs = 5_000L),
                event("e6", AttemptSourceType.PRACTICE, correct = false, revision = true, offsetMs = 6_000L),
                event("e7", AttemptSourceType.PRACTICE, correct = true, revision = true, offsetMs = 7_000L),
                event("e8", AttemptSourceType.PRACTICE, correct = true, revision = true, offsetMs = 8_000L),
            ),
        )!!
        assertFalse(afterMastered.needsRevision)
        assertEquals(2, afterMastered.consecutiveCorrectRevision)
        assertEquals(baseTime + 8_000L, afterMastered.masteredAtEpochMs)

        // 6. Later regression re-queues mistake
        val afterRegressed = UserProgressReducer.reduce(
            qId,
            listOf(
                event("e1", AttemptSourceType.PRACTICE, correct = false, revision = false, offsetMs = 1_000L),
                event("e7", AttemptSourceType.PRACTICE, correct = true, revision = true, offsetMs = 7_000L),
                event("e8", AttemptSourceType.PRACTICE, correct = true, revision = true, offsetMs = 8_000L),
                event("e9", AttemptSourceType.MOCK, correct = false, revision = false, offsetMs = 9_000L),
            ),
        )!!
        assertTrue(afterRegressed.needsRevision)
        assertEquals(0, afterRegressed.consecutiveCorrectRevision)
        assertNull(afterRegressed.masteredAtEpochMs)
    }

    @Test
    fun `idempotent writes answer update clearAnswer and rebuildUserProgress remain consistent`() = runBlocking {
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createContainer(clock)
        container.seedImporter.ensureSeeded()

        val q = container.questionRepository.getQuestionById("dev_pak_001")!!
        val wrongOpt = q.options.first { it.optionId != q.correctOptionId }.optionId

        // Idempotent direct recording
        val input = QuestionAttemptInput(
            sourceType = AttemptSourceType.PRACTICE,
            sourceId = "manual_sess_1",
            question = q,
            selectedOptionId = wrongOpt,
            answeringDurationMs = 3_000L,
            answeredAtEpochMs = clock.nowEpochMs(),
            isMistakeRevision = false,
        )
        container.recordQuestionAttemptUseCase(input)
        container.recordQuestionAttemptUseCase(input)
        assertEquals(1, container.database.progressDao().getEventsForQuestion(q.questionId).size)
        val initialProgress = container.database.progressDao().getUserProgress(q.questionId)!!
        assertTrue(initialProgress.needsRevision)

        // Practice CHECK_AT_END session: save wrong, update to right, clearAnswer -> event removed
        val session = container.practiceRepository.createSession(
            PracticeSetupConfig(
                mode = PracticeMode.SUBJECT,
                selectedSubjectIds = setOf("pak_studies"),
                feedbackMode = FeedbackMode.CHECK_AT_END,
                targetQuestionCount = 5,
                difficultyFilter = DifficultyFilter.MIXED,
                attemptFilter = AttemptFilter.ALL,
            ),
        ).getOrThrow()
        val sDetail = container.practiceRepository.observeSessionDetail(session.sessionId).first()!!
        val targetQ = sDetail.items.last { it.question.questionId != q.questionId }.question
        val targetWrong = targetQ.options.first { it.optionId != targetQ.correctOptionId }.optionId

        container.practiceRepository.saveAnswer(
            sessionId = session.sessionId,
            questionId = targetQ.questionId,
            selectedOptionId = targetWrong,
            answeringDurationMs = 2_000L,
            currentQuestionIndex = 0,
            accumulatedTimeMs = 2_000L,
        ).getOrThrow()
        assertTrue(container.database.progressDao().getUserProgress(targetQ.questionId)!!.needsRevision)

        container.practiceRepository.saveAnswer(
            sessionId = session.sessionId,
            questionId = targetQ.questionId,
            selectedOptionId = targetQ.correctOptionId,
            answeringDurationMs = 3_000L,
            currentQuestionIndex = 0,
            accumulatedTimeMs = 5_000L,
        ).getOrThrow()
        val updatedProgress = container.database.progressDao().getUserProgress(targetQ.questionId)!!
        assertEquals(1, updatedProgress.totalAttempts)
        assertEquals(1, updatedProgress.correctCount)
        assertFalse(updatedProgress.needsRevision)

        container.practiceRepository.clearAnswer(
            sessionId = session.sessionId,
            questionId = targetQ.questionId,
            currentQuestionIndex = 0,
            accumulatedTimeMs = 6_000L,
        ).getOrThrow()
        assertNull(container.database.progressDao().getUserProgress(targetQ.questionId))

        // Wipe user_progress and verify RebuildUserProgressUseCase restores exact row
        container.database.progressDao().clearAllUserProgress()
        assertNull(container.database.progressDao().getUserProgress(q.questionId))
        val rebuiltCount = container.rebuildUserProgressUseCase()
        assertEquals(1, rebuiltCount)
        assertEquals(initialProgress, container.database.progressDao().getUserProgress(q.questionId))
    }

    @Test
    fun `in-progress mock logs nothing while submitted mock logs answered-only without changing mock scoring`() = runBlocking {
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createContainer(clock)
        container.seedImporter.ensureSeeded()

        val bp = container.mockBlueprintRepository.saveCustomBlueprint(
            CustomMockConfig(
                title = "Progress Hook Mock",
                durationMinutes = 15,
                questionCount = 10,
                positiveMarks = BigDecimal("1.00"),
                negativeMarks = BigDecimal("0.25"),
            ),
        ).getOrThrow()
        val attempt = container.startMockAttemptUseCase.startBlueprint(bp.blueprintId).getOrThrow()
        val detail = container.mockAttemptRepository.observeAttemptDetail(attempt.attemptId).first()!!

        // Answer Q1 right, Q2 wrong, leave Q3..Q10 unanswered
        val q1 = detail.questions[0].question
        val q2 = detail.questions[1].question
        val q2Wrong = q2.options.first { it.optionId != q2.correctOptionId }.optionId

        container.mockAttemptRepository.saveAnswer(
            attemptId = attempt.attemptId,
            questionId = q1.questionId,
            selectedOptionId = q1.correctOptionId,
            currentQuestionIndex = 0,
            answeringDurationDeltaMs = 3_000L,
        )
        container.mockAttemptRepository.saveAnswer(
            attemptId = attempt.attemptId,
            questionId = q2.questionId,
            selectedOptionId = q2Wrong,
            currentQuestionIndex = 1,
            answeringDurationDeltaMs = 4_000L,
        )

        // While IN_PROGRESS -> zero mock progress events logged!
        assertEquals(0, container.database.progressDao().getAllEventsOrdered().size)

        // Submit -> exact BigDecimal score 1.00 - 0.25 = 0.75 AND exactly 2 events logged!
        clock.advanceBy(10_000L)
        val submitted = container.mockAttemptRepository.submitAttempt(attempt.attemptId, isAutoSubmit = false).getOrThrow()
        assertEquals(MockAttemptStatus.SUBMITTED, submitted.status)
        assertEquals("0.75", submitted.netScore.toPlainString())
        assertEquals(1, submitted.correctCount)
        assertEquals(1, submitted.incorrectCount)
        assertEquals(8, submitted.unansweredCount)

        val events = container.database.progressDao().getAllEventsOrdered()
        assertEquals(2, events.size)
        assertTrue(events.all { it.sourceType == AttemptSourceType.MOCK && it.sourceId == attempt.attemptId })
        assertTrue(container.database.progressDao().getUserProgress(q2.questionId)!!.needsRevision)
        assertFalse(container.database.progressDao().getUserProgress(q1.questionId)!!.needsRevision)
        assertNull(container.database.progressDao().getUserProgress(detail.questions[2].question.questionId))
    }

    @Test
    fun `mistake revision workflow masters after 2 consecutive correct answers while bookmark stays independent`() = runBlocking {
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createContainer(clock)
        container.seedImporter.ensureSeeded()

        val q = container.questionRepository.getQuestionById("dev_pak_002")!!
        val wrongOpt = q.options.first { it.optionId != q.correctOptionId }.optionId

        // Bookmark and answer wrongly in normal practice
        container.bookmarkRepository.toggleBookmark(q.questionId)
        val initialSession = container.practiceRepository.createSession(
            PracticeSetupConfig(
                mode = PracticeMode.SUBJECT,
                selectedSubjectIds = setOf("pak_studies"),
                feedbackMode = FeedbackMode.IMMEDIATE,
                targetQuestionCount = 5,
            ),
        ).getOrThrow()
        container.practiceRepository.saveAnswer(initialSession.sessionId, q.questionId, wrongOpt, 2_000L, 0, 2_000L)
        container.practiceRepository.completeSession(initialSession.sessionId, 2_000L)

        assertTrue(container.revisionRepository.getRevisionCandidateQuestionIds().contains(q.questionId))

        // Revision round 1 -> correct (streak = 1, still needs revision)
        clock.advanceBy(1_000L)
        val rev1 = container.startMistakesRevisionUseCase(explicitQuestionIds = listOf(q.questionId)).getOrThrow()
        assertEquals(PracticeMode.MISTAKES_REVISION, rev1.practiceMode)
        container.practiceRepository.saveAnswer(rev1.sessionId, q.questionId, q.correctOptionId, 2_000L, 0, 2_000L)
        container.practiceRepository.completeSession(rev1.sessionId, 2_000L)

        var missedItem = container.revisionRepository.observeMissedQuestions().first().first { it.questionId == q.questionId }
        assertTrue(missedItem.needsRevision)
        assertEquals(1, missedItem.consecutiveCorrectRevision)
        assertTrue(missedItem.isBookmarked)

        // Revision round 2 -> correct (streak = 2, mastered!)
        clock.advanceBy(1_000L)
        val rev2 = container.startMistakesRevisionUseCase(explicitQuestionIds = listOf(q.questionId)).getOrThrow()
        container.practiceRepository.saveAnswer(rev2.sessionId, q.questionId, q.correctOptionId, 2_000L, 0, 2_000L)
        container.practiceRepository.completeSession(rev2.sessionId, 2_000L)

        missedItem = container.revisionRepository.observeMissedQuestions().first().first { it.questionId == q.questionId }
        assertFalse(missedItem.needsRevision)
        assertEquals(2, missedItem.consecutiveCorrectRevision)
        assertNotNull(missedItem.masteredAtEpochMs)
        assertFalse(container.revisionRepository.getRevisionCandidateQuestionIds().contains(q.questionId))

        // Bookmark MUST remain independent of mastery!
        assertTrue(missedItem.isBookmarked)
        assertTrue(container.bookmarkRepository.observeBookmarkedQuestionIds().first().contains(q.questionId))
    }
}
