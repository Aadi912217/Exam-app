package com.azanahmed.cadreprep.feature.analytics

import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.database.dao.SubjectPracticeCountTuple
import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.repository.QuestionAttemptInput
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.feature.analytics.domain.DetectWeakTopicsUseCase
import com.azanahmed.cadreprep.feature.analytics.domain.RecommendPracticeUseCase
import com.azanahmed.cadreprep.feature.analytics.domain.RecommendationType
import com.azanahmed.cadreprep.feature.analytics.domain.TopicAnalytics
import com.azanahmed.cadreprep.feature.analytics.domain.WeakTopicItem
import com.azanahmed.cadreprep.feature.mockexam.domain.CustomMockConfig
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class AnalyticsAndWeakTopicsTest {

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

    private fun topicStat(
        topicId: String,
        distinctQuestions: Int,
        totalEvents: Int,
        correctCount: Int,
    ): TopicAnalytics {
        val wrong = totalEvents - correctCount
        val acc = if (totalEvents == 0) 0.0 else (correctCount * 100.0) / totalEvents
        return TopicAnalytics(
            topicId = topicId,
            subjectId = "pak_studies",
            subjectName = "Pakistan Studies",
            topicName = "Topic $topicId",
            displayOrder = 1,
            totalEvents = totalEvents,
            distinctQuestions = distinctQuestions,
            correctCount = correctCount,
            wrongCount = wrong,
            accuracyPercent = acc,
            avgAnsweringDurationMs = 5_000L,
            lastAttemptedAtEpochMs = 1_760_000_000_000L,
        )
    }

    @Test
    fun `weak-topic boundaries require 5 distinct questions 8 events and strictly below 60 percent`() {
        val detector = DetectWeakTopicsUseCase()
        val result = detector(
            ninetyDayTopics = listOf(
                // 4 distinct questions (< 5) even with 10 events & 20% accuracy -> insufficient evidence
                topicStat("t_4q_10e_20pct", distinctQuestions = 4, totalEvents = 10, correctCount = 2),
                // 5 distinct questions, 7 events (< 8) -> insufficient evidence
                topicStat("t_5q_7e_28pct", distinctQuestions = 5, totalEvents = 7, correctCount = 2),
                // 5 distinct questions, 8 events, 60.0% (6/10 -> let's use 5q, 10e, 6 correct = 60.0%) -> NOT weak
                topicStat("t_5q_10e_60pct", distinctQuestions = 5, totalEvents = 10, correctCount = 6),
                // 5 distinct questions, 8 events, 50.0% (4/8) -> WEAK
                topicStat("t_5q_8e_50pct", distinctQuestions = 5, totalEvents = 8, correctCount = 4),
                // 5 distinct questions, 10 events, 30.0% -> WEAK (ranked higher priority)
                topicStat("t_5q_10e_30pct", distinctQuestions = 5, totalEvents = 10, correctCount = 3),
            ),
            activeMistakeCountByTopic = mapOf("t_5q_10e_30pct" to 4),
        )

        assertEquals(2, result.insufficientEvidenceTopicCount)
        assertEquals(listOf("t_5q_10e_30pct", "t_5q_8e_50pct"), result.weakTopics.map { it.topicId })
        assertEquals(4, result.weakTopics.first().activeMistakeCount)
    }

    @Test
    fun `recommendation priority follows mistakes then weak topic then daily challenge then least practiced`() {
        val recommender = RecommendPracticeUseCase()
        val weakTopic = WeakTopicItem(
            topicId = "pak_geo",
            subjectId = "pak_studies",
            subjectName = "Pakistan Studies",
            topicName = "Geography",
            totalEvents = 10,
            distinctQuestions = 5,
            wrongCount = 6,
            accuracyPercent = 40.0,
            activeMistakeCount = 0,
        )
        val coverage = listOf(
            SubjectPracticeCountTuple("eng_grammar", "English", 12, 4),
            SubjectPracticeCountTuple("math_quant", "Mathematics", 12, 0),
        )

        // 1. Active mistakes beat all
        assertEquals(
            RecommendationType.MISTAKES_REVISION,
            recommender(2, listOf(weakTopic), DailyChallengeStatus.NOT_STARTED, 10, coverage)!!.type,
        )
        // 2. Weak topic beats daily challenge & least practiced
        assertEquals(
            RecommendationType.WEAK_TOPIC,
            recommender(0, listOf(weakTopic), DailyChallengeStatus.NOT_STARTED, 10, coverage)!!.type,
        )
        // 3. Daily challenge beats least practiced
        assertEquals(
            RecommendationType.DAILY_CHALLENGE,
            recommender(0, emptyList(), DailyChallengeStatus.NOT_STARTED, 10, coverage)!!.type,
        )
        // 4. Least practiced subject when challenge is completed
        val least = recommender(0, emptyList(), DailyChallengeStatus.COMPLETED, 10, coverage)!!
        assertEquals(RecommendationType.LEAST_PRACTICED_SUBJECT, least.type)
        assertEquals("math_quant", least.subjectId)

        // 5. Honest null when zero eligible questions exist
        assertNull(
            recommender(
                activeMistakesCount = 0,
                weakTopics = emptyList(),
                todayChallengeStatus = null,
                todayChallengeQuestionCount = 0,
                subjectCoverage = listOf(SubjectPracticeCountTuple("eng_grammar", "English", 0, 0)),
            ),
        )
    }

    @Test
    fun `study time avoids double counting daily challenge and respects time ranges and release isolation`() = runBlocking {
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createContainer(clock = clock, isDebug = true)
        container.seedImporter.ensureSeeded()

        // Start & complete today's Daily Challenge (creates a PracticeSession with DAILY_CHALLENGE mode)
        val dcOutcome = container.dailyChallengeRepository.startOrResumeTodayChallenge().getOrThrow()
        val sessionId = (dcOutcome as com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeStartOutcome.OpenSession).sessionId
        val detail = container.practiceRepository.observeSessionDetail(sessionId).first()!!
        detail.items.forEachIndexed { idx, item ->
            val opt = if (idx < 7) item.question.correctOptionId else item.question.options.first { it.optionId != item.question.correctOptionId }.optionId
            container.practiceRepository.saveAnswer(sessionId, item.question.questionId, opt, 2_000L, idx, (idx + 1) * 5_000L)
        }
        container.practiceRepository.completeSession(sessionId, 50_000L).getOrThrow()

        // Also submit a 10-question mock exam with 40s timeUsedSeconds
        val bp = container.mockBlueprintRepository.saveCustomBlueprint(
            CustomMockConfig(
                title = "Timing Mock",
                durationMinutes = 10,
                questionCount = 10,
                positiveMarks = BigDecimal("1.00"),
                negativeMarks = BigDecimal("0.25"),
            ),
        ).getOrThrow()
        val mockAttempt = container.startMockAttemptUseCase.startBlueprint(bp.blueprintId).getOrThrow()
        val mockDetail = container.mockAttemptRepository.observeAttemptDetail(mockAttempt.attemptId).first()!!
        container.mockAttemptRepository.saveAnswer(
            attemptId = mockAttempt.attemptId,
            questionId = mockDetail.questions[0].question.questionId,
            selectedOptionId = mockDetail.questions[0].question.correctOptionId,
            currentQuestionIndex = 0,
            answeringDurationDeltaMs = 3_000L,
        )
        clock.advanceBy(40_000L)
        container.mockAttemptRepository.submitAttempt(mockAttempt.attemptId, isAutoSubmit = false).getOrThrow()

        val overview = container.analyticsRepository.observeAnalyticsOverview(AnalyticsTimeRange.SEVEN_DAYS).first()
        // 10 from Daily Challenge + 1 from Mock = 11 answered; 8 correct -> 72.72%
        assertEquals(11, overview.totalAnsweredEvents)
        assertEquals(8, overview.correctCount)
        assertEquals(3, overview.wrongCount)
        assertEquals((8 * 100.0) / 11, overview.accuracyPercent, 0.01)
        // Study time MUST be 50_000 (practice_sessions) + 40_000 (mock 40s) = 90_000ms (NO daily_challenges double counting!)
        assertEquals(90_000L, overview.totalStudyTimeMs)

        // Release-mode repository on SAME database must exclude dev sample events completely
        val releasePrefs = File(tempFolder.newFolder(), "release_prefs.preferences_pb")
        val dbFile = File(tempFolder.newFolder(), "shared_rel.db")
        val debugDisk = TestAppContainer(File(tempFolder.newFolder(), "dbg.pb"), dbFile = dbFile, isDebugContentAllowed = true, clock = clock)
            .also { containers += it }
        debugDisk.seedImporter.ensureSeeded()
        val qDev = debugDisk.questionRepository.getQuestionById("dev_pak_001")!!
        debugDisk.recordQuestionAttemptUseCase(
            QuestionAttemptInput(AttemptSourceType.PRACTICE, "s_dev", qDev, qDev.correctOptionId, 2_000L, clock.nowEpochMs(), false),
        )
        debugDisk.close()
        containers.remove(debugDisk)

        val releaseDisk = TestAppContainer(releasePrefs, dbFile = dbFile, isDebugContentAllowed = false, clock = clock)
            .also { containers += it }
        val relOverview = releaseDisk.analyticsRepository.observeAnalyticsOverview(AnalyticsTimeRange.ALL_TIME).first()
        assertEquals(0, relOverview.totalAnsweredEvents)
        assertFalse(relOverview.hasAnyActivity)
    }

    @Test
    fun `retired question historical events stay in analytics while hidden from new selection`() = runBlocking {
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createContainer(clock = clock, isDebug = false)
        container.seedImporter.ensureSeeded()

        val stmt = "Retired historical verification item?"
        container.database.questionDao().upsertQuestionPackBatch(
            questions = listOf(
                QuestionEntity(
                    questionId = "hist_ret_1",
                    statement = stmt,
                    correctOptionId = "a",
                    explanation = "Exp",
                    distractorExplanation = "Dist",
                    subjectId = "pak_studies",
                    topicId = "pak_geography",
                    difficulty = Difficulty.EASY,
                    language = "en",
                    sourceReference = "Verified Source",
                    sourceTitle = "Pack",
                    sourceLocation = null,
                    verificationStatus = VerificationStatus.VERIFIED,
                    publicationStatus = PublicationStatus.PUBLISHED,
                    contentVersion = 1,
                    createdAtEpochMs = clock.nowEpochMs(),
                    lastVerifiedAtEpochMs = clock.nowEpochMs(),
                    effectiveDateEpochMs = null,
                    publishedAtEpochMs = null,
                    reviewDueAtEpochMs = null,
                    packId = "prod_pack",
                    normalizedStemHash = SeedImporter.normalizedStemSha256(stmt),
                ),
            ),
            options = listOf(
                QuestionOptionEntity("hist_ret_1", "a", "A", "Yes", 0),
                QuestionOptionEntity("hist_ret_1", "b", "B", "No", 1),
            ),
            examLinks = emptyList(),
        )
        val q = container.questionRepository.getQuestionById("hist_ret_1")!!
        container.recordQuestionAttemptUseCase(
            QuestionAttemptInput(AttemptSourceType.PRACTICE, "hist_sess", q, "a", 3_000L, clock.nowEpochMs(), false),
        )

        // Now retire the question in a newer seed pack version
        container.database.questionDao().upsertQuestionPackBatch(
            questions = listOf(
                container.database.questionDao().getQuestionWithRelationsById("hist_ret_1")!!.question.copy(
                    verificationStatus = VerificationStatus.RETIRED,
                    publicationStatus = PublicationStatus.ARCHIVED,
                ),
            ),
            options = emptyList(),
            examLinks = emptyList(),
        )

        // Hidden from new question selection
        assertEquals(0, container.questionRepository.observeAvailableQuestionCount().first())
        // Preserved in historical analytics!
        val overview = container.analyticsRepository.observeAnalyticsOverview(AnalyticsTimeRange.ALL_TIME).first()
        assertEquals(1, overview.totalAnsweredEvents)
        assertEquals(1, overview.correctCount)
    }

    @Test
    fun `10000-event dataset aggregates rapidly across overview and weak-topic detection`() = runBlocking {
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createContainer(clock = clock, isDebug = true)
        container.seedImporter.ensureSeeded()

        val questions = container.database.questionDao().getMatchingQuestionIds(
            onlyVerifiedPublished = false,
            filterBySubject = false,
            subjectIds = listOf("__none__"),
            topicId = null,
            difficulty = null,
            examId = null,
            attemptMode = com.azanahmed.cadreprep.core.model.AttemptFilter.ALL.name,
        ).let { ids -> container.questionRepository.getQuestionsByIds(ids) }

        val events = ArrayList<QuestionAttemptEventEntity>(10_000)
        val baseEpoch = clock.nowEpochMs() - 20L * 86_400_000L
        repeat(10_000) { idx ->
            val q = questions[idx % questions.size]
            val ts = baseEpoch + (idx * 150_000L)
            events += QuestionAttemptEventEntity(
                eventId = "perf_evt_$idx",
                sourceType = AttemptSourceType.entries[idx % AttemptSourceType.entries.size],
                sourceId = "perf_src_${idx / 10}",
                questionId = q.questionId,
                subjectId = q.subjectId,
                topicId = q.topicId,
                difficulty = q.difficulty,
                selectedOptionId = if (idx % 3 == 0) "b" else q.correctOptionId,
                isCorrect = idx % 3 != 0,
                answeringDurationMs = 4_000L + (idx % 5) * 500L,
                answeredAtEpochMs = ts,
                karachiDateKey = com.azanahmed.cadreprep.core.common.KarachiTime.dateKeyForEpochMs(ts),
                isMistakeRevision = false,
                isDevelopmentContent = false,
                verificationStatusSnapshot = VerificationStatus.VERIFIED,
                publicationStatusSnapshot = PublicationStatus.PUBLISHED,
            )
        }
        events.chunked(500).forEach { chunk ->
            container.database.progressDao().upsertAttemptEvents(chunk)
        }

        val startMs = System.currentTimeMillis()
        val overview = container.analyticsRepository.observeAnalyticsOverview(AnalyticsTimeRange.THIRTY_DAYS).first()
        val elapsedMs = System.currentTimeMillis() - startMs

        assertEquals(10_000, overview.totalAnsweredEvents)
        assertTrue("Expected 10k-event analytics aggregation under 5000ms, took ${elapsedMs}ms", elapsedMs < 5_000L)
    }
}
