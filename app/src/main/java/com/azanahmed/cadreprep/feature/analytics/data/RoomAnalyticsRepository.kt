package com.azanahmed.cadreprep.feature.analytics.data

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.common.KarachiTime
import com.azanahmed.cadreprep.core.database.dao.AnalyticsDao
import com.azanahmed.cadreprep.core.database.dao.DailyChallengeDao
import com.azanahmed.cadreprep.core.database.dao.RevisionDao
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.Phase4Constants
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.feature.analytics.domain.AnalyticsOverview
import com.azanahmed.cadreprep.feature.analytics.domain.CalculateAnalyticsOverviewUseCase
import com.azanahmed.cadreprep.feature.analytics.domain.DetectWeakTopicsUseCase
import com.azanahmed.cadreprep.feature.analytics.domain.HomeProgressSummary
import com.azanahmed.cadreprep.feature.analytics.domain.RecommendPracticeUseCase
import com.azanahmed.cadreprep.feature.analytics.domain.RecommendedPractice
import com.azanahmed.cadreprep.feature.analytics.domain.SubjectAnalytics
import com.azanahmed.cadreprep.feature.analytics.domain.SubjectAnalyticsDetail
import com.azanahmed.cadreprep.feature.analytics.domain.toDomain
import kotlin.math.roundToLong
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn

interface AnalyticsRepository {
    fun observeAnalyticsOverview(timeRange: AnalyticsTimeRange): Flow<AnalyticsOverview>

    fun observeSubjectAnalyticsDetail(
        subjectId: String,
        timeRange: AnalyticsTimeRange,
    ): Flow<SubjectAnalyticsDetail?>

    fun observeHomeProgressSummary(): Flow<HomeProgressSummary>

    fun observeRecommendedPractice(): Flow<RecommendedPractice?>
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomAnalyticsRepository(
    private val analyticsDao: AnalyticsDao,
    private val revisionDao: RevisionDao,
    private val dailyChallengeDao: DailyChallengeDao,
    private val questionRepository: QuestionRepository,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val detectWeakTopicsUseCase: DetectWeakTopicsUseCase = DetectWeakTopicsUseCase(),
    private val calculateOverviewUseCase: CalculateAnalyticsOverviewUseCase = CalculateAnalyticsOverviewUseCase(),
    private val recommendPracticeUseCase: RecommendPracticeUseCase = RecommendPracticeUseCase(),
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
) : AnalyticsRepository {

    private val onlyVerifiedPublished: Boolean
        get() = !questionRepository.isDebugContentAllowed

    private fun ownerIdFlow(): Flow<String> =
        activeOwnerProvider?.activeOwnerId ?: flowOf(OwnerScope.GUEST_OWNER_ID)

    override fun observeAnalyticsOverview(timeRange: AnalyticsTimeRange): Flow<AnalyticsOverview> = flow {
        val nowEpochMs = clock.nowEpochMs()
        val windowStartMs = windowStartEpochMs(nowEpochMs, timeRange)
        val ninetyDayStartMs = KarachiTime.windowStartEpochMs(
            nowEpochMs = nowEpochMs,
            windowDays = Phase4Constants.WEAK_TOPIC_WINDOW_DAYS,
        )

        emitAll(
            ownerIdFlow().flatMapLatest { ownerId ->
                val coreMetricsFlow = combine(
                    analyticsDao.observeSummaryInWindow(windowStartMs, onlyVerifiedPublished, ownerId),
                    analyticsDao.observePracticeStudyTimeMsInWindow(windowStartMs, onlyVerifiedPublished, ownerId),
                    analyticsDao.observeMockStudyTimeMsInWindow(windowStartMs, onlyVerifiedPublished, ownerId),
                    revisionDao.observeMistakeSummary(onlyVerifiedPublished, ownerId),
                    revisionDao.observeAllMissedQuestions(onlyVerifiedPublished, ownerId),
                ) { summary, practiceStudyMs, mockStudyMs, mistakeSummary, missedItems ->
                    CoreAnalyticsBundle(
                        summary = summary,
                        practiceStudyMs = practiceStudyMs,
                        mockStudyMs = mockStudyMs,
                        activeMistakesCount = mistakeSummary.activeMistakesCount,
                        masteredMistakesCount = mistakeSummary.masteredCount,
                        activeMistakesByTopic = missedItems
                            .filter { it.needsRevision }
                            .groupingBy { it.topicId }
                            .eachCount(),
                    )
                }

                val breakdownFlow = combine(
                    analyticsDao.observeSubjectAggregationsInWindow(windowStartMs, onlyVerifiedPublished, ownerId),
                    analyticsDao.observeDailyTrendsInWindow(windowStartMs, onlyVerifiedPublished, ownerId),
                    analyticsDao.observeSourceComparisonsInWindow(windowStartMs, onlyVerifiedPublished, ownerId),
                    analyticsDao.observeTopicAggregationsInWindow(
                        ninetyDayStartMs,
                        onlyVerifiedPublished,
                        subjectId = null,
                        ownerId = ownerId,
                    ),
                ) { subjects, dailyTrends, sourceComparisons, ninetyDayTopics ->
                    BreakdownBundle(
                        subjects = subjects,
                        dailyTrends = dailyTrends,
                        sourceComparisons = sourceComparisons,
                        ninetyDayTopics = ninetyDayTopics.map { it.toDomain() },
                    )
                }

                combine(coreMetricsFlow, breakdownFlow) { core, breakdown ->
                    val weakTopicEval = detectWeakTopicsUseCase(
                        ninetyDayTopics = breakdown.ninetyDayTopics,
                        activeMistakeCountByTopic = core.activeMistakesByTopic,
                    )
                    calculateOverviewUseCase(
                        timeRange = timeRange,
                        nowEpochMs = clock.nowEpochMs(),
                        summary = core.summary,
                        practiceStudyTimeMs = core.practiceStudyMs,
                        mockStudyTimeMs = core.mockStudyMs,
                        activeMistakesCount = core.activeMistakesCount,
                        masteredMistakesCount = core.masteredMistakesCount,
                        subjects = breakdown.subjects,
                        dailyTrends = breakdown.dailyTrends,
                        sourceTuples = breakdown.sourceComparisons,
                        weakTopicResult = weakTopicEval,
                    )
                }
            },
        )
    }.flowOn(dispatchers.io)

    override fun observeSubjectAnalyticsDetail(
        subjectId: String,
        timeRange: AnalyticsTimeRange,
    ): Flow<SubjectAnalyticsDetail?> = flow {
        val nowEpochMs = clock.nowEpochMs()
        val windowStartMs = windowStartEpochMs(nowEpochMs, timeRange)
        val ninetyDayStartMs = KarachiTime.windowStartEpochMs(
            nowEpochMs = nowEpochMs,
            windowDays = Phase4Constants.WEAK_TOPIC_WINDOW_DAYS,
        )

        emitAll(
            ownerIdFlow().flatMapLatest { ownerId ->
                combine(
                    analyticsDao.observeSubjectAggregationsInWindow(windowStartMs, onlyVerifiedPublished, ownerId),
                    analyticsDao.observeTopicAggregationsInWindow(windowStartMs, onlyVerifiedPublished, subjectId, ownerId),
                    analyticsDao.observeTopicAggregationsInWindow(ninetyDayStartMs, onlyVerifiedPublished, subjectId, ownerId),
                ) { subjects, windowTopics, ninetyDayTopics ->
                    val subjectTuple = subjects.firstOrNull { it.subjectId == subjectId } ?: return@combine null
                    val accuracy = if (subjectTuple.totalEvents <= 0) {
                        0.0
                    } else {
                        (subjectTuple.correctCount * 100.0) / subjectTuple.totalEvents
                    }
                    val subjectAnalytics = SubjectAnalytics(
                        subjectId = subjectTuple.subjectId,
                        subjectName = subjectTuple.subjectName,
                        displayOrder = subjectTuple.displayOrder,
                        totalEvents = subjectTuple.totalEvents,
                        distinctQuestions = subjectTuple.distinctQuestions,
                        correctCount = subjectTuple.correctCount,
                        wrongCount = subjectTuple.wrongCount,
                        accuracyPercent = accuracy,
                        avgAnsweringDurationMs = if (subjectTuple.totalEvents <= 0) {
                            0L
                        } else {
                            subjectTuple.avgAnsweringDurationMs.roundToLong()
                        },
                        lastAttemptedAtEpochMs = subjectTuple.lastAttemptedAtEpochMs,
                    )
                    val weakIds = detectWeakTopicsUseCase(ninetyDayTopics.map { it.toDomain() })
                        .weakTopics
                        .map { it.topicId }
                        .toSet()

                    SubjectAnalyticsDetail(
                        subject = subjectAnalytics,
                        timeRange = timeRange,
                        topics = windowTopics.map { it.toDomain() },
                        weakTopicIds = weakIds,
                    )
                }
            },
        )
    }.flowOn(dispatchers.io)

    override fun observeHomeProgressSummary(): Flow<HomeProgressSummary> =
        ownerIdFlow().flatMapLatest { ownerId ->
            combine(
                analyticsDao.observeSummaryInWindow(0L, onlyVerifiedPublished, ownerId),
                analyticsDao.observePracticeStudyTimeMsInWindow(0L, onlyVerifiedPublished, ownerId),
                analyticsDao.observeMockStudyTimeMsInWindow(0L, onlyVerifiedPublished, ownerId),
                revisionDao.observeMistakeSummary(onlyVerifiedPublished, ownerId),
            ) { summary, practiceStudyMs, mockStudyMs, mistakes ->
                val answered = summary.totalEvents
                HomeProgressSummary(
                    totalAnsweredEvents = answered,
                    accuracyPercent = if (answered <= 0) 0.0 else (summary.correctCount * 100.0) / answered,
                    totalStudyTimeMs = practiceStudyMs.coerceAtLeast(0L) + mockStudyMs.coerceAtLeast(0L),
                    activeMistakesCount = mistakes.activeMistakesCount,
                    masteredCount = mistakes.masteredCount,
                )
            }
        }.flowOn(dispatchers.io)

    override fun observeRecommendedPractice(): Flow<RecommendedPractice?> = flow {
        val nowEpochMs = clock.nowEpochMs()
        val todayKey = KarachiTime.dateKeyForEpochMs(nowEpochMs)
        val ninetyDayStartMs = KarachiTime.windowStartEpochMs(
            nowEpochMs = nowEpochMs,
            windowDays = Phase4Constants.WEAK_TOPIC_WINDOW_DAYS,
        )

        emitAll(
            ownerIdFlow().flatMapLatest { ownerId ->
                combine(
                    revisionDao.observeMistakeSummary(onlyVerifiedPublished, ownerId),
                    analyticsDao.observeTopicAggregationsInWindow(ninetyDayStartMs, onlyVerifiedPublished, null, ownerId),
                    dailyChallengeDao.observeChallengeWithQuestions(todayKey, ownerId),
                    analyticsDao.observeSubjectPracticeCoverage(onlyVerifiedPublished, ownerId),
                ) { mistakes, ninetyDayTopics, todayChallenge, coverage ->
                    val weakEval = detectWeakTopicsUseCase(ninetyDayTopics.map { it.toDomain() })
                    val challenge = todayChallenge?.challenge
                    val challengeVisible = challenge != null && (!onlyVerifiedPublished || !challenge.isDevelopmentContent)
                    recommendPracticeUseCase(
                        activeMistakesCount = mistakes.activeMistakesCount,
                        weakTopics = weakEval.weakTopics,
                        todayChallengeStatus = if (challengeVisible) challenge?.status else null,
                        todayChallengeQuestionCount = if (challengeVisible) (challenge?.questionCount ?: 0) else 0,
                        subjectCoverage = coverage,
                    )
                }
            },
        )
    }.flowOn(dispatchers.io)

    private fun windowStartEpochMs(nowEpochMs: Long, timeRange: AnalyticsTimeRange): Long {
        val days = timeRange.windowDays ?: return 0L
        return KarachiTime.windowStartEpochMs(nowEpochMs, days)
    }

    private data class CoreAnalyticsBundle(
        val summary: com.azanahmed.cadreprep.core.database.dao.ProgressSummaryTuple,
        val practiceStudyMs: Long,
        val mockStudyMs: Long,
        val activeMistakesCount: Int,
        val masteredMistakesCount: Int,
        val activeMistakesByTopic: Map<String, Int>,
    )

    private data class BreakdownBundle(
        val subjects: List<com.azanahmed.cadreprep.core.database.dao.SubjectAggregationTuple>,
        val dailyTrends: List<com.azanahmed.cadreprep.core.database.dao.DailyTrendTuple>,
        val sourceComparisons: List<com.azanahmed.cadreprep.core.database.dao.SourceComparisonTuple>,
        val ninetyDayTopics: List<com.azanahmed.cadreprep.feature.analytics.domain.TopicAnalytics>,
    )
}
