package com.azanahmed.cadreprep.feature.dailychallenge

import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.common.KarachiTime
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeEntity
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.feature.dailychallenge.domain.CalculateStreakUseCase
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeGenerationResult
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeQuestionCandidate
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeStartOutcome
import com.azanahmed.cadreprep.feature.dailychallenge.domain.GenerateDailyChallengeUseCase
import java.io.File
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class DailyChallengeAndStreakTest {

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
    fun `karachi date key and daily challenge selection remain deterministic across device timezones and roll over at PKT midnight`() = runBlocking {
        // 2025-10-09 18:59:00 UTC = 2025-10-09 23:59:00 PKT (UTC+5)
        val pkt2359 = 1_760_036_340_000L
        // 2025-10-09 19:01:00 UTC = 2025-10-10 00:01:00 PKT (UTC+5)
        val pkt0001 = 1_760_036_460_000L

        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            val laBefore = KarachiTime.dateKeyForEpochMs(pkt2359)
            val laAfter = KarachiTime.dateKeyForEpochMs(pkt0001)

            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Karachi"))
            val pkBefore = KarachiTime.dateKeyForEpochMs(pkt2359)
            val pkAfter = KarachiTime.dateKeyForEpochMs(pkt0001)

            assertEquals("2025-10-09", laBefore)
            assertEquals("2025-10-09", pkBefore)
            assertEquals("2025-10-10", laAfter)
            assertEquals("2025-10-10", pkAfter)
        } finally {
            TimeZone.setDefault(originalTz)
        }

        val c1 = createContainer(clock = FakeAppClock(pkt2359), isDebug = true)
        val c2 = createContainer(clock = FakeAppClock(pkt2359), isDebug = true)
        c1.seedImporter.ensureSeeded()
        c2.seedImporter.ensureSeeded()

        c1.dailyChallengeRepository.ensureTodayChallenge()
        c2.dailyChallengeRepository.ensureTodayChallenge()
        val dc1 = c1.database.dailyChallengeDao().getChallengeWithQuestions("2025-10-09")!!
        val dc2 = c2.database.dailyChallengeDao().getChallengeWithQuestions("2025-10-09")!!
        assertEquals(10, dc1.questions.size)
        assertEquals(
            dc1.questions.sortedBy { it.orderIndex }.map { it.questionId },
            dc2.questions.sortedBy { it.orderIndex }.map { it.questionId },
        )
    }

    @Test
    fun `daily challenge excludes expired current affairs avoids recent 14d repeats and prevents restarting completed day`() = runBlocking {
        // 2026-10-01 UTC -> after dev current affairs reviewDueAtEpochMs (2026-09-01 = 1788220800000L)
        val afterExpiryClock = FakeAppClock(1_790_812_800_000L)
        val container = createContainer(clock = afterExpiryClock, isDebug = true)
        container.seedImporter.ensureSeeded()

        val allIds = container.questionRepository.getMatchingQuestionIds(emptySet(), null, null, null, com.azanahmed.cadreprep.core.model.AttemptFilter.ALL)
        val questions = container.questionRepository.getQuestionsByIds(allIds)
        val expiryMap = container.database.catalogDao().getActiveSubjects().associate { it.subjectId to it.supportsTemporalExpiry }
        val candidates = questions.map { DailyChallengeQuestionCandidate(it, expiryMap[it.subjectId] ?: false) }

        val generator = GenerateDailyChallengeUseCase()
        val genAfterExpiry = generator(
            dateKey = "2026-10-01",
            nowEpochMs = afterExpiryClock.nowEpochMs(),
            candidates = candidates,
            recentlyChallengedQuestionIds = emptySet(),
            isDebugContentAllowed = true,
        ) as DailyChallengeGenerationResult.Ready

        assertTrue(
            "Expired current affairs questions must be excluded",
            genAfterExpiry.selectedQuestions.none { it.subjectId == "current_affairs" },
        )
        assertTrue(
            "Balanced selection should span multiple subjects",
            genAfterExpiry.selectedQuestions.map { it.subjectId }.distinct().size >= 5,
        )

        // Verify recent-14-day avoidance
        val recentSet = genAfterExpiry.selectedQuestions.map { it.questionId }.toSet()
        val genNextDay = generator(
            dateKey = "2026-10-02",
            nowEpochMs = afterExpiryClock.nowEpochMs() + 86_400_000L,
            candidates = candidates,
            recentlyChallengedQuestionIds = recentSet,
            isDebugContentAllowed = true,
        ) as DailyChallengeGenerationResult.Ready
        assertTrue(
            "Next day challenge must avoid recently used questions when >=10 fresh questions remain",
            genNextDay.selectedQuestions.none { it.questionId in recentSet },
        )

        // Fewer than 10 eligible questions -> honest Unavailable result
        val unavailable = generator(
            dateKey = "2026-10-01",
            nowEpochMs = afterExpiryClock.nowEpochMs(),
            candidates = candidates.take(9),
            recentlyChallengedQuestionIds = emptySet(),
            isDebugContentAllowed = true,
        )
        assertTrue(unavailable is DailyChallengeGenerationResult.Unavailable)

        // Cannot restart completed challenge on same day
        val start = container.dailyChallengeRepository.startOrResumeTodayChallenge().getOrThrow()
        val sessionId = (start as DailyChallengeStartOutcome.OpenSession).sessionId
        val detail = container.practiceRepository.observeSessionDetail(sessionId).first()!!
        detail.items.forEachIndexed { idx, item ->
            container.practiceRepository.saveAnswer(sessionId, item.question.questionId, item.question.correctOptionId, 1_500L, idx, (idx + 1) * 1_500L)
        }
        container.practiceRepository.completeSession(sessionId, 15_000L).getOrThrow()

        val retryOutcome = container.dailyChallengeRepository.startOrResumeTodayChallenge().getOrThrow()
        assertTrue(retryOutcome is DailyChallengeStartOutcome.AlreadyCompleted)
        assertEquals(sessionId, (retryOutcome as DailyChallengeStartOutcome.AlreadyCompleted).sessionId)
    }

    @Test
    fun `release build with zero published questions reports daily challenge unavailable honestly`() = runBlocking {
        val container = createContainer(isDebug = false)
        val summary = container.dailyChallengeRepository.ensureTodayChallenge()
        assertFalse(summary.isAvailable)
        assertEquals(0, summary.eligibleQuestionCount)
        assertTrue(container.dailyChallengeRepository.startOrResumeTodayChallenge().isFailure)
    }

    @Test
    fun `streak calculation handles completed today completed yesterday missed gap and longest streak accurately`() = runBlocking {
        val calc = CalculateStreakUseCase()
        // Today in PKT for 1_760_000_000_000L is 2025-10-09
        val now = 1_760_000_000_000L
        assertEquals("2025-10-09", KarachiTime.dateKeyForEpochMs(now))

        // Completed today + yesterday + day before, plus an older 4-day streak
        val streakToday = calc(
            completedDateKeys = listOf(
                "2025-10-01", "2025-10-02", "2025-10-03", "2025-10-04",
                "2025-10-07", "2025-10-08", "2025-10-09",
            ),
            nowEpochMs = now,
        )
        assertEquals(3, streakToday.currentStreakDays)
        assertEquals(4, streakToday.longestStreakDays)
        assertTrue(streakToday.completedToday)

        // Not yet completed today, but completed yesterday + day before -> streak still alive (2)
        val streakYesterday = calc(
            completedDateKeys = listOf("2025-10-07", "2025-10-08"),
            nowEpochMs = now,
        )
        assertEquals(2, streakYesterday.currentStreakDays)
        assertFalse(streakYesterday.completedToday)

        // Missed both yesterday and today -> current streak resets to 0 while longest preserves 3
        val streakBroken = calc(
            completedDateKeys = listOf("2025-10-05", "2025-10-06", "2025-10-07"),
            nowEpochMs = now,
        )
        assertEquals(0, streakBroken.currentStreakDays)
        assertEquals(3, streakBroken.longestStreakDays)

        // Repository streak observation filters out dev challenges in release mode
        val container = createContainer(clock = FakeAppClock(now), isDebug = false)
        container.database.dailyChallengeDao().insertChallengeWithQuestions(
            challenge = DailyChallengeEntity(
                dateKey = "2025-10-09",
                challengeId = "dc_dev",
                isDevelopmentContent = true,
                questionCount = 10,
                practiceSessionId = null,
                status = DailyChallengeStatus.COMPLETED,
                correctCount = 10,
                wrongCount = 0,
                unansweredCount = 0,
                durationMs = 10_000L,
                createdAtEpochMs = now,
                startedAtEpochMs = now,
                completedAtEpochMs = now,
            ),
            questions = emptyList(),
        )
        val releaseStreak = container.dailyChallengeRepository.observeStreakSummary().first()
        assertEquals(0, releaseStreak.currentStreakDays)
        assertEquals(0, releaseStreak.totalCompletedDays)
    }
}
