package com.azanahmed.cadreprep.feature.dailychallenge.domain

import com.azanahmed.cadreprep.core.common.KarachiTime
import com.azanahmed.cadreprep.core.model.Phase4Constants
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.model.VerificationStatus
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlin.random.Random

class GenerateDailyChallengeUseCase {

    operator fun invoke(
        dateKey: String,
        nowEpochMs: Long,
        candidates: List<DailyChallengeQuestionCandidate>,
        recentlyChallengedQuestionIds: Set<String>,
        isDebugContentAllowed: Boolean,
        targetCount: Int = Phase4Constants.DAILY_CHALLENGE_QUESTION_COUNT,
    ): DailyChallengeGenerationResult {
        val eligible = candidates
            .filter { candidate ->
                val q = candidate.question
                val visibilityOk = if (isDebugContentAllowed) {
                    q.verificationStatus != VerificationStatus.RETIRED &&
                        q.publicationStatus != PublicationStatus.ARCHIVED
                } else {
                    q.isProductionApproved
                }
                val notExpired = !(candidate.supportsTemporalExpiry &&
                    q.reviewDueAtEpochMs != null &&
                    q.reviewDueAtEpochMs < nowEpochMs)
                visibilityOk && notExpired
            }
            .map { it.question }
            .distinctBy { it.questionId }
            .sortedBy { it.questionId }

        if (eligible.size < targetCount) {
            val reason = if (!isDebugContentAllowed && eligible.isEmpty()) {
                "No verified published questions are installed in this release build for Daily Challenge yet."
            } else {
                "Daily Challenge requires at least $targetCount eligible non-expired questions (currently ${eligible.size} available)."
            }
            return DailyChallengeGenerationResult.Unavailable(
                eligibleCount = eligible.size,
                requiredCount = targetCount,
                reason = reason,
            )
        }

        val fingerprint = eligible.joinToString(",") { it.questionId }
        val seed = deterministicSeed("$dateKey|$fingerprint")
        val rng = Random(seed)

        val freshCandidates = eligible.filter { it.questionId !in recentlyChallengedQuestionIds }
        val recentFallback = eligible.filter { it.questionId in recentlyChallengedQuestionIds }

        val pickedFresh = pickSubjectBalanced(freshCandidates, targetCount, Random(rng.nextLong()))
        val selected = if (pickedFresh.size >= targetCount) {
            pickedFresh.take(targetCount)
        } else {
            val needed = targetCount - pickedFresh.size
            val pickedIds = pickedFresh.map { it.questionId }.toSet()
            val extra = pickSubjectBalanced(
                candidates = recentFallback.filter { it.questionId !in pickedIds },
                limit = needed,
                rng = Random(rng.nextLong()),
            )
            pickedFresh + extra
        }

        return DailyChallengeGenerationResult.Ready(
            selectedQuestions = selected,
            isDevelopmentContent = selected.any { it.isDevelopmentSample },
        )
    }

    private fun pickSubjectBalanced(
        candidates: List<Question>,
        limit: Int,
        rng: Random,
    ): List<Question> {
        if (candidates.isEmpty() || limit <= 0) return emptyList()
        val subjectQueues = candidates
            .groupBy { it.subjectId }
            .entries
            .sortedBy { it.key }
            .map { (_, list) ->
                ArrayDeque(list.sortedBy { it.questionId }.shuffled(Random(rng.nextLong())))
            }
            .shuffled(Random(rng.nextLong()))

        val result = mutableListOf<Question>()
        var progressed = true
        while (result.size < limit && progressed) {
            progressed = false
            for (queue in subjectQueues) {
                if (result.size >= limit) break
                if (queue.isNotEmpty()) {
                    result += queue.removeFirst()
                    progressed = true
                }
            }
        }
        return result
    }

    private fun deterministicSeed(input: String): Long {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        var value = 0L
        for (i in 0 until 8) {
            value = (value shl 8) or (digest[i].toLong() and 0xffL)
        }
        return value
    }
}

class CalculateStreakUseCase {

    operator fun invoke(
        completedDateKeys: List<String>,
        nowEpochMs: Long,
        recentWindowDays: Int = 7,
    ): StreakSummary {
        val todayKey = KarachiTime.dateKeyForEpochMs(nowEpochMs)
        val completedSet = completedDateKeys.toHashSet()
        val recentDays = KarachiTime.recentDateKeys(nowEpochMs, recentWindowDays).map { key ->
            DailyStreakDay(
                dateKey = key,
                shortLabel = KarachiTime.shortLabelForDateKey(key),
                isCompleted = key in completedSet,
                isToday = key == todayKey,
            )
        }

        if (completedSet.isEmpty()) {
            return StreakSummary(
                currentStreakDays = 0,
                longestStreakDays = 0,
                totalCompletedDays = 0,
                completedToday = false,
                lastCompletedDateKey = null,
                recentDays = recentDays,
            )
        }

        val sortedAscending = completedSet.sorted()
        val completedToday = todayKey in completedSet
        val yesterdayKey = KarachiTime.shiftDateKey(todayKey, -1)

        val currentStreak = when {
            completedToday -> countBackwardConsecutive(todayKey, completedSet)
            yesterdayKey in completedSet -> countBackwardConsecutive(yesterdayKey, completedSet)
            else -> 0
        }

        var longestStreak = 0
        var running = 0
        var prevEpochDay: Long? = null
        sortedAscending.forEach { key ->
            val epochDay = KarachiTime.epochDayFromDateKey(key)
            running = if (prevEpochDay != null && epochDay == prevEpochDay!! + 1L) {
                running + 1
            } else {
                1
            }
            if (running > longestStreak) {
                longestStreak = running
            }
            prevEpochDay = epochDay
        }

        return StreakSummary(
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            totalCompletedDays = completedSet.size,
            completedToday = completedToday,
            lastCompletedDateKey = sortedAscending.lastOrNull(),
            recentDays = recentDays,
        )
    }

    private fun countBackwardConsecutive(
        startKey: String,
        completedSet: Set<String>,
    ): Int {
        var streak = 0
        var cursor = startKey
        while (cursor in completedSet) {
            streak += 1
            cursor = KarachiTime.shiftDateKey(cursor, -1)
        }
        return streak
    }
}
