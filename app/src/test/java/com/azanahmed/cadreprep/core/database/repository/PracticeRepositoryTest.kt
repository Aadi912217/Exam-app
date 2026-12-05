package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import com.azanahmed.cadreprep.core.model.PracticeSetupConfig
import com.azanahmed.cadreprep.core.model.QuestionReport
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PracticeRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var clock: FakeAppClock
    private lateinit var container: TestAppContainer

    @Before
    fun setUp() {
        clock = FakeAppClock(1_760_000_000_000L)
        container = TestAppContainer(
            prefsFile = File(tempFolder.newFolder(), "prefs.preferences_pb"),
            isDebugContentAllowed = true,
            clock = clock,
        )
    }

    @After
    fun tearDown() {
        container.close()
    }

    @Test
    fun `subject practice handles target larger than available questions without duplicates`() = runBlocking {
        val config = PracticeSetupConfig(
            mode = PracticeMode.SUBJECT,
            selectedSubjectIds = setOf("pak_studies"),
            targetQuestionCount = 30,
        )
        val available = container.practiceRepository.observeMatchingQuestionCount(config).first()
        assertEquals(12, available)

        val session = container.practiceRepository.createSession(config).getOrThrow()
        assertEquals(12, session.totalQuestions)
        assertEquals(12, session.orderedQuestionIds.distinct().size)
    }

    @Test
    fun `topic difficulty random and exam modes select eligible distinct questions`() = runBlocking {
        // Topic mode
        val topicSession = container.practiceRepository.createSession(
            PracticeSetupConfig(
                mode = PracticeMode.TOPIC,
                selectedSubjectIds = setOf("basic_math"),
                selectedTopicId = "math_percentages",
                targetQuestionCount = 10,
            ),
        ).getOrThrow()
        assertTrue(topicSession.totalQuestions >= 2)
        val topicQuestions = container.questionRepository.getQuestionsByIds(topicSession.orderedQuestionIds)
        assertTrue(topicQuestions.all { it.topicId == "math_percentages" })

        // Difficulty mode
        val hardSession = container.practiceRepository.createSession(
            PracticeSetupConfig(
                mode = PracticeMode.DIFFICULTY,
                difficultyFilter = DifficultyFilter.HARD,
                targetQuestionCount = 20,
            ),
        ).getOrThrow()
        val hardQuestions = container.questionRepository.getQuestionsByIds(hardSession.orderedQuestionIds)
        assertTrue(hardQuestions.isNotEmpty())
        assertTrue(hardQuestions.all { it.difficulty == Difficulty.HARD })

        // Random multi-subject mode
        val randomSession = container.practiceRepository.createSession(
            PracticeSetupConfig(
                mode = PracticeMode.RANDOM,
                selectedSubjectIds = setOf("eng_grammar", "comp_knowledge"),
                targetQuestionCount = 20,
            ),
        ).getOrThrow()
        assertEquals(20, randomSession.totalQuestions)
        assertEquals(20, randomSession.orderedQuestionIds.distinct().size)
        val randomQuestions = container.questionRepository.getQuestionsByIds(randomSession.orderedQuestionIds)
        assertTrue(randomQuestions.all { it.subjectId in setOf("eng_grammar", "comp_knowledge") })

        // Exam-specific mode
        val examSession = container.practiceRepository.createSession(
            PracticeSetupConfig(
                mode = PracticeMode.EXAM,
                selectedExamProfileId = "fpsc_general_recruitment",
                targetQuestionCount = 20,
            ),
        ).getOrThrow()
        assertTrue(examSession.totalQuestions >= 10)
        val examQuestions = container.questionRepository.getQuestionsByIds(examSession.orderedQuestionIds)
        assertTrue(
            examQuestions.all { q ->
                q.associatedExamMappings.any { it.examId == "fpsc_general_recruitment" }
            },
        )
    }

    @Test
    fun `attempt filter unattempted and previously attempted tracks answered history`() = runBlocking {
        val allSubjectConfig = PracticeSetupConfig(
            mode = PracticeMode.SUBJECT,
            selectedSubjectIds = setOf("islamic_studies"),
            targetQuestionCount = 10,
        )
        val session = container.practiceRepository.createSession(allSubjectConfig).getOrThrow()
        val firstQuestion = container.questionRepository.getQuestionById(session.orderedQuestionIds.first())!!
        container.practiceRepository.saveAnswer(
            sessionId = session.sessionId,
            questionId = firstQuestion.questionId,
            selectedOptionId = firstQuestion.correctOptionId,
            answeringDurationMs = 2_500L,
            currentQuestionIndex = 0,
            accumulatedTimeMs = 2_500L,
        ).getOrThrow()

        val unattemptedCount = container.practiceRepository.observeMatchingQuestionCount(
            allSubjectConfig.copy(attemptFilter = AttemptFilter.UNATTEMPTED_ONLY),
        ).first()
        val attemptedCount = container.practiceRepository.observeMatchingQuestionCount(
            allSubjectConfig.copy(attemptFilter = AttemptFilter.PREVIOUSLY_ATTEMPTED),
        ).first()

        assertEquals(11, unattemptedCount)
        assertEquals(1, attemptedCount)
        assertEquals(1, container.practiceRepository.observeTodayAnsweredCount().first())
    }

    @Test
    fun `completing session calculates exact accuracy and zero negative marking`() = runBlocking {
        val session = container.practiceRepository.createSession(
            PracticeSetupConfig(
                mode = PracticeMode.SUBJECT,
                selectedSubjectIds = setOf("everyday_science"),
                feedbackMode = FeedbackMode.CHECK_AT_END,
                targetQuestionCount = 10,
            ),
        ).getOrThrow()

        val questions = container.questionRepository.getQuestionsByIds(session.orderedQuestionIds)
        // Answer 4 correctly, 2 wrongly, leave 4 unanswered
        questions.take(4).forEachIndexed { idx, q ->
            container.practiceRepository.saveAnswer(
                sessionId = session.sessionId,
                questionId = q.questionId,
                selectedOptionId = q.correctOptionId,
                answeringDurationMs = 3_000L,
                currentQuestionIndex = idx,
                accumulatedTimeMs = (idx + 1) * 3_000L,
            ).getOrThrow()
        }
        questions.drop(4).take(2).forEachIndexed { idx, q ->
            val wrongOpt = q.options.first { it.optionId != q.correctOptionId }
            container.practiceRepository.saveAnswer(
                sessionId = session.sessionId,
                questionId = q.questionId,
                selectedOptionId = wrongOpt.optionId,
                answeringDurationMs = 2_000L,
                currentQuestionIndex = 4 + idx,
                accumulatedTimeMs = 15_000L,
            ).getOrThrow()
        }

        val completed = container.practiceRepository.completeSession(session.sessionId, 20_000L).getOrThrow()
        assertEquals(PracticeSessionStatus.COMPLETED, completed.status)
        assertEquals(4, completed.correctCount)
        assertEquals(2, completed.wrongCount)
        assertEquals(4, completed.unansweredCount)
        assertEquals(40, completed.accuracyPercent)
        assertEquals(20_000L, completed.accumulatedTimeMs)
    }

    @Test
    fun `question report repository enforces 500 char limit and prevents duplicate same version reason`() = runBlocking {
        container.seedImporter.ensureSeeded()
        val tooLong = "x".repeat(QuestionReport.MAX_DETAILS_LENGTH + 1)
        val rejected = container.questionReportRepository.submitReport(
            questionId = "dev_pak_001",
            contentVersion = 1,
            reason = QuestionReportReason.WRONG_ANSWER,
            details = tooLong,
        )
        assertTrue(rejected.isFailure)

        val accepted = container.questionReportRepository.submitReport(
            questionId = "dev_pak_001",
            contentVersion = 1,
            reason = QuestionReportReason.WRONG_ANSWER,
            details = "Option B needs verification",
        )
        assertTrue(accepted.isSuccess)

        val duplicate = container.questionReportRepository.submitReport(
            questionId = "dev_pak_01",
            contentVersion = 1,
            reason = QuestionReportReason.WRONG_ANSWER,
            details = "Submitting again",
        )
        assertTrue(duplicate.isFailure)
    }
}
