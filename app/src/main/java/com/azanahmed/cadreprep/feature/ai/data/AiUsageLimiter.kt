package com.azanahmed.cadreprep.feature.ai.data

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.KarachiTime
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface UsageGateResult {
    data object Allowed : UsageGateResult
    data class RejectedDuplicate(val message: String) : UsageGateResult
    data class RejectedCooldown(val retryAfterMs: Long, val message: String) : UsageGateResult
    data class RejectedDailyCap(val message: String) : UsageGateResult
}

class AiUsageLimiter(
    private val clock: AppClock,
    private val cooldownMs: Long = AiPolicyConstants.MIN_COOLDOWN_BETWEEN_REQUESTS_MS,
    private val dailyCap: Int = AiPolicyConstants.DAILY_AI_REQUEST_SOFT_CAP,
) {
    private val mutex = Mutex()
    private val inFlightKeys = linkedSetOf<String>()
    private var lastRequestEpochMs: Long = -1L
    private var currentDateKey: String = ""
    private var countForDay: Int = 0

    suspend fun tryAcquire(requestKey: String): UsageGateResult = mutex.withLock {
        if (requestKey in inFlightKeys) {
            return@withLock UsageGateResult.RejectedDuplicate(
                "An AI request is already running. Please wait or cancel first.",
            )
        }
        val now = clock.nowEpochMs()
        val dateKey = KarachiTime.dateKeyForEpochMs(now)
        if (dateKey != currentDateKey) {
            currentDateKey = dateKey
            countForDay = 0
        }
        if (countForDay >= dailyCap) {
            return@withLock UsageGateResult.RejectedDailyCap(
                "You reached today's local AI helper limit ($dailyCap requests). Your offline practice, mock exams, and analytics remain unlimited.",
            )
        }
        if (lastRequestEpochMs >= 0L && now >= lastRequestEpochMs) {
            val elapsed = now - lastRequestEpochMs
            if (elapsed < cooldownMs) {
                val waitMs = cooldownMs - elapsed
                return@withLock UsageGateResult.RejectedCooldown(
                    retryAfterMs = waitMs,
                    message = "Please wait a moment before sending another AI request.",
                )
            }
        }
        inFlightKeys += requestKey
        lastRequestEpochMs = now
        countForDay += 1
        UsageGateResult.Allowed
    }

    suspend fun release(requestKey: String) {
        mutex.withLock {
            inFlightKeys.remove(requestKey)
        }
    }

    suspend fun currentDailyUsageCount(): Int = mutex.withLock {
        val dateKey = KarachiTime.dateKeyForEpochMs(clock.nowEpochMs())
        if (dateKey == currentDateKey) countForDay else 0
    }
}
