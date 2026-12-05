package com.azanahmed.cadreprep.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.entity.PracticeAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.PatternVerificationStatus
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import com.azanahmed.cadreprep.core.model.ReportLocalStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CadrePrepDatabaseTest {

    private lateinit var database: CadrePrepDatabase
    private lateinit var seedImporter: SeedImporter
    private lateinit var clock: FakeAppClock
    private val dispatchers = AppDispatchers(
        io = Dispatchers.Unconfined,
        default = Dispatchers.Unconfined,
        main = Dispatchers.Main,
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        clock = FakeAppClock(1_760_000_000_000L)
        database = Room.inMemoryDatabaseBuilder(context, CadrePrepDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        seedImporter = SeedImporter(
            context = context,
            database = database,
            dispatchers = dispatchers,
            clock = clock,
            isDebugContentAllowed = true,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `initial seed loads catalog taxonomy and 120 dev questions across 10 subjects without fake exam configs`() = runBlocking {
        seedImporter.ensureSeeded()

        val authorities = database.catalogDao().getAuthoritiesWithSources()
        assertEquals(6, authorities.size)
        val gb = authorities.first { it.authority.id == "gb_recruitment" }
        assertFalse(gb.authority.isOfficialCommission)
        assertEquals(ExamCategory.GILGIT_BALTISTAN, gb.authority.category)
        assertEquals("Regional Recruitment Category", gb.authority.classificationLabel)

        val exams = database.catalogDao().getExamsWithFocusAreas()
        assertEquals(6, exams.size)
        exams.forEach { exam ->
            assertEquals(
                PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
                exam.exam.patternVerificationStatus,
            )
            assertTrue(
                database.catalogDao().observeConfigurationsForExam(exam.exam.id).first().isEmpty(),
            )
        }

        val subjects = database.catalogDao().getActiveSubjects()
        assertEquals(10, subjects.size)
        val topics = database.catalogDao().getAllActiveTopics()
        assertEquals(60, topics.size)

        val totalQuestions = database.questionDao().observeAvailableQuestionCount(onlyVerifiedPublished = false).first()
        assertEquals(120, totalQuestions)

        val prodCount = database.questionDao().observeAvailableQuestionCount(onlyVerifiedPublished = true).first()
        assertEquals(0, prodCount)

        subjects.forEach { subject ->
            val count = database.questionDao().observeMatchingQuestionCount(
                onlyVerifiedPublished = false,
                filterBySubject = true,
                subjectIds = listOf(subject.subjectId),
                topicId = null,
                difficulty = null,
                examId = null,
                attemptMode = AttemptFilter.ALL.name,
            ).first()
            assertEquals("Expected 12 questions in ${subject.subjectId}", 12, count)
        }
    }

    @Test
    fun `seed importer is idempotent across repeated invocations`() = runBlocking {
        val first = seedImporter.ensureSeeded()
        assertTrue(first.catalogImportedCount > 0)
        assertEquals(120, first.questionImportedCount)

        val second = seedImporter.ensureSeeded()
        assertEquals(0, second.catalogImportedCount)
        assertEquals(0, second.questionImportedCount)
    }

    @Test(expected = SQLiteConstraintException::class)
    fun `unique normalized stem hash rejects duplicate question stem at database level`() = runBlocking {
        seedImporter.ensureSeeded()
        val existing = database.questionDao().getQuestionWithRelationsById("dev_pak_001")!!
        val duplicate = existing.question.copy(questionId = "dev_pak_duplicate_test")
        database.questionDao().insertQuestionStrict(duplicate)
        Unit
    }

    @Test
    fun `seed pack upgrade updates question text and preserves existing user sessions answers bookmarks and reports`() = runBlocking {
        seedImporter.ensureSeeded()

        val sessionId = "user_session_upgrade_test"
        val targetQ = "dev_pak_001"
        val created = database.practiceDao().createSessionWithQuestions(
            session = PracticeSessionEntity(
                sessionId = sessionId,
                practiceMode = PracticeMode.SUBJECT,
                feedbackMode = FeedbackMode.IMMEDIATE,
                title = "Pakistan Studies",
                filterTopicId = null,
                filterExamId = null,
                difficultyFilter = DifficultyFilter.MIXED,
                attemptFilter = AttemptFilter.ALL,
                currentQuestionIndex = 0,
                status = PracticeSessionStatus.IN_PROGRESS,
                totalQuestions = 1,
                correctCount = 0,
                wrongCount = 0,
                unansweredCount = 1,
                startedAtEpochMs = clock.nowEpochMs(),
                completedAtEpochMs = null,
                accumulatedTimeMs = 1_500L,
                lastActiveAtEpochMs = clock.nowEpochMs(),
            ),
            subjectFilters = emptyList(),
            sessionQuestions = listOf(
                PracticeSessionQuestionEntity(sessionId = sessionId, orderIndex = 0, questionId = targetQ),
            ),
        )
        assertTrue(created)

        val existingQ = database.questionDao().getQuestionWithRelationsById(targetQ)!!
        database.practiceDao().saveAnswerAndUpdateSession(
            answer = PracticeAnswerEntity(
                sessionId = sessionId,
                questionId = targetQ,
                selectedOptionId = existingQ.question.correctOptionId,
                isCorrect = true,
                answeringDurationMs = 2_000L,
                answeredAtEpochMs = clock.nowEpochMs(),
            ),
            currentIndex = 0,
            accumulatedTimeMs = 3_000L,
        )
        database.interactionDao().toggleBookmark(targetQ, clock.nowEpochMs())
        database.interactionDao().insertQuestionReport(
            com.azanahmed.cadreprep.core.database.entity.QuestionReportEntity(
                reportId = "rep_1",
                questionId = targetQ,
                contentVersion = 1,
                reportType = QuestionReportReason.TYPO_GRAMMAR,
                details = "Minor wording check",
                createdAtEpochMs = clock.nowEpochMs(),
                localStatus = ReportLocalStatus.QUEUED_LOCAL,
            ),
        )

        // Upgrade a separate custom pack from v1 -> v2 while verifying user history survives
        val v1Pack = """
            {
              "packId": "upgrade_pack",
              "seedVersion": 1,
              "packTier": "PRODUCTION",
              "questions": [
                {
                  "questionId": "upg_q1",
                  "statement": "Which range separates Pakistan and Afghanistan?",
                  "options": [
                    {"optionId": "a", "label": "A", "text": "Hindu Kush", "orderIndex": 0},
                    {"optionId": "b", "label": "B", "text": "Karakoram", "orderIndex": 1},
                    {"optionId": "c", "label": "C", "text": "Kirthar", "orderIndex": 2},
                    {"optionId": "d", "label": "D", "text": "Salt Range", "orderIndex": 3}
                  ],
                  "correctOptionId": "a",
                  "explanation": "Hindu Kush lies along the northwest border.",
                  "distractorExplanation": "Other ranges are internal or northern.",
                  "subjectId": "pak_studies",
                  "topicId": "pak_geography",
                  "difficulty": "EASY",
                  "sourceReference": "Pakistan Studies Geography Reference",
                  "sourceTitle": "Geography Review",
                  "verificationStatus": "VERIFIED",
                  "publicationStatus": "PUBLISHED",
                  "contentVersion": 1,
                  "createdAtEpochMs": 1760000000000,
                  "lastVerifiedAtEpochMs": 1760000000000
                }
              ]
            }
        """.trimIndent()
        assertEquals(1, seedImporter.importQuestionPackFromJson(v1Pack, "test_v1.json"))

        val v2Pack = """
            {
              "packId": "upgrade_pack",
              "seedVersion": 2,
              "packTier": "PRODUCTION",
              "questions": [
                {
                  "questionId": "upg_q1",
                  "statement": "Which mountain range lies along Pakistan's northwestern frontier with Afghanistan?",
                  "options": [
                    {"optionId": "a", "label": "A", "text": "Hindu Kush", "orderIndex": 0},
                    {"optionId": "b", "label": "B", "text": "Karakoram", "orderIndex": 1},
                    {"optionId": "c", "label": "C", "text": "Kirthar", "orderIndex": 2},
                    {"optionId": "d", "label": "D", "text": "Salt Range", "orderIndex": 3}
                  ],
                  "correctOptionId": "a",
                  "explanation": "Updated explanation.",
                  "distractorExplanation": "Other ranges are internal or northern.",
                  "subjectId": "pak_studies",
                  "topicId": "pak_geography",
                  "difficulty": "EASY",
                  "sourceReference": "Pakistan Studies Geography Reference",
                  "sourceTitle": "Geography Review",
                  "verificationStatus": "VERIFIED",
                  "publicationStatus": "PUBLISHED",
                  "contentVersion": 2,
                  "createdAtEpochMs": 1760000000000,
                  "lastVerifiedAtEpochMs": 1760001000000
                }
              ]
            }
        """.trimIndent()
        assertEquals(1, seedImporter.importQuestionPackFromJson(v2Pack, "test_v2.json"))

        val updatedQ = database.questionDao().getQuestionWithRelationsById("upg_q1")!!
        assertEquals(2, updatedQ.question.contentVersion)
        assertTrue(updatedQ.question.statement.contains("northwestern frontier"))

        // Existing user session, answers, bookmark, and report remain intact
        val persistedSession = database.practiceDao().getSessionWithRelations(sessionId)
        assertNotNull(persistedSession)
        assertEquals(1, persistedSession!!.answers.size)
        assertTrue(database.interactionDao().isBookmarked(targetQ))
        assertEquals(1, database.interactionDao().getReportsForQuestion(targetQ).size)
    }

    @Test
    fun `1200 synthetic questions query and chunked loading perform rapidly without overflow`() = runBlocking {
        seedImporter.ensureSeeded()
        val questions = mutableListOf<QuestionEntity>()
        val options = mutableListOf<QuestionOptionEntity>()
        val subjects = database.catalogDao().getActiveSubjects()
        val topicsBySubj = database.catalogDao().getAllActiveTopics().groupBy { it.subjectId }

        repeat(1200) { idx ->
            val subject = subjects[idx % subjects.size]
            val topic = topicsBySubj[subject.subjectId]!!.first()
            val qId = "perf_q_$idx"
            val statement = "Synthetic benchmark question number $idx for ${subject.subjectId}?"
            questions += QuestionEntity(
                questionId = qId,
                statement = statement,
                correctOptionId = "a",
                explanation = "Explanation $idx",
                distractorExplanation = "Distractor $idx",
                subjectId = subject.subjectId,
                topicId = topic.topicId,
                difficulty = Difficulty.entries[idx % 3],
                language = "en",
                sourceReference = "Synthetic Benchmark $idx",
                sourceTitle = "Benchmark Pack",
                sourceLocation = null,
                verificationStatus = VerificationStatus.VERIFIED,
                publicationStatus = PublicationStatus.PUBLISHED,
                contentVersion = 1,
                createdAtEpochMs = 1_760_000_000_000L,
                lastVerifiedAtEpochMs = 1_760_000_000_000L,
                effectiveDateEpochMs = if (subject.supportsTemporalExpiry) 1_760_000_000_000L else null,
                publishedAtEpochMs = if (subject.supportsTemporalExpiry) 1_760_000_000_000L else null,
                reviewDueAtEpochMs = if (subject.supportsTemporalExpiry) 1_770_000_000_000L else null,
                packId = "perf_pack",
                normalizedStemHash = SeedImporter.normalizedStemSha256(statement),
            )
            listOf("A", "B", "C", "D").forEachIndexed { optIdx, label ->
                options += QuestionOptionEntity(
                    questionId = qId,
                    optionId = label.lowercase(),
                    label = label,
                    text = "Option $label for $idx",
                    orderIndex = optIdx,
                )
            }
        }

        questions.chunked(200).forEach { batch ->
            val batchIds = batch.map { it.questionId }.toSet()
            database.questionDao().upsertQuestionPackBatch(
                questions = batch,
                options = options.filter { it.questionId in batchIds },
                examLinks = emptyList(),
            )
        }

        val startMs = System.currentTimeMillis()
        val prodCount = database.questionDao().observeAvailableQuestionCount(onlyVerifiedPublished = true).first()
        assertEquals(1200, prodCount)

        val ids = database.questionDao().getMatchingQuestionIds(
            onlyVerifiedPublished = true,
            filterBySubject = false,
            subjectIds = listOf("__none__"),
            topicId = null,
            difficulty = null,
            examId = null,
            attemptMode = AttemptFilter.ALL.name,
        )
        assertEquals(1200, ids.size)

        val loadedAllChunked = ids.chunked(500).flatMap { chunk ->
            database.questionDao().getQuestionsWithRelationsByIds(chunk)
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertEquals(1200, loadedAllChunked.size)
        assertTrue("Expected fast Room query under 5000ms, took ${elapsedMs}ms", elapsedMs < 5_000L)
    }

    @Test
    fun `upserting answer updates selection without creating duplicate rows`() = runBlocking {
        seedImporter.ensureSeeded()
        val sessionId = "no_dup_answer_session"
        val qId = "dev_eng_001"
        val qRel = database.questionDao().getQuestionWithRelationsById(qId)!!
        val wrongOptId = qRel.options.first { it.optionId != qRel.question.correctOptionId }.optionId
        val correctOptId = qRel.question.correctOptionId
        database.practiceDao().createSessionWithQuestions(
            session = PracticeSessionEntity(
                sessionId = sessionId,
                practiceMode = PracticeMode.SUBJECT,
                feedbackMode = FeedbackMode.CHECK_AT_END,
                title = "English Grammar",
                filterTopicId = null,
                filterExamId = null,
                difficultyFilter = DifficultyFilter.MIXED,
                attemptFilter = AttemptFilter.ALL,
                currentQuestionIndex = 0,
                status = PracticeSessionStatus.IN_PROGRESS,
                totalQuestions = 1,
                correctCount = 0,
                wrongCount = 0,
                unansweredCount = 1,
                startedAtEpochMs = clock.nowEpochMs(),
                completedAtEpochMs = null,
                accumulatedTimeMs = 0L,
                lastActiveAtEpochMs = clock.nowEpochMs(),
            ),
            subjectFilters = emptyList(),
            sessionQuestions = listOf(PracticeSessionQuestionEntity(sessionId, 0, qId)),
        )

        database.practiceDao().saveAnswerAndUpdateSession(
            answer = PracticeAnswerEntity(sessionId, qId, wrongOptId, false, 1_000L, clock.nowEpochMs()),
            currentIndex = 0,
            accumulatedTimeMs = 1_000L,
        )
        database.practiceDao().saveAnswerAndUpdateSession(
            answer = PracticeAnswerEntity(sessionId, qId, correctOptId, true, 1_500L, clock.nowEpochMs() + 500L),
            currentIndex = 0,
            accumulatedTimeMs = 1_500L,
        )

        val answers = database.practiceDao().getAnswersForSession(sessionId)
        assertEquals(1, answers.size)
        assertEquals(correctOptId, answers.first().selectedOptionId)
        assertTrue(answers.first().isCorrect)
    }
}
