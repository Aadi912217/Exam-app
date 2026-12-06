package com.azanahmed.cadreprep.feature.mockexam.domain

import com.azanahmed.cadreprep.core.common.AppClock

class ClockRecoveryPolicy {

    fun evaluateRemainingTime(
        attempt: MockExamAttempt,
        nowEpochMs: Long,
        nowElapsedRealtimeMs: Long,
        nowBootCount: Int,
    ): ClockRecoveryResult {
        val totalDurationMs = (attempt.durationSeconds.toLong().coerceAtLeast(0L)) * 1_000L

        if (attempt.status.isTerminal) {
            return ClockRecoveryResult(
                remainingMs = 0L,
                isExpired = true,
                elapsedUsedSeconds = attempt.timeUsedSeconds,
                anomalyType = if (attempt.clockAnomalyDetected) {
                    ClockAnomalyType.CLOCK_MOVED_BACKWARD
                } else {
                    ClockAnomalyType.NONE
                },
                anomalyReason = attempt.clockAnomalyReason,
            )
        }

        if (attempt.status == MockAttemptStatus.READY ||
            attempt.startedAtEpochMs == null ||
            attempt.deadlineEpochMs == null
        ) {
            return ClockRecoveryResult(
                remainingMs = totalDurationMs,
                isExpired = false,
                elapsedUsedSeconds = 0,
                anomalyType = ClockAnomalyType.NONE,
                anomalyReason = null,
            )
        }

        val startedEpoch = attempt.startedAtEpochMs
        val deadlineEpoch = attempt.deadlineEpochMs
        val lastKnownRemaining = attempt.lastKnownRemainingMs.coerceIn(0L, totalDurationMs)
        val startedElapsed = attempt.startedElapsedRealtimeMs
        val lastUpdatedElapsed = attempt.lastUpdatedElapsedRealtimeMs
        val lastUpdatedEpoch = attempt.lastUpdatedEpochMs ?: startedEpoch
        val startedBoot = attempt.startedBootCount

        val bootCountMatches = if (startedBoot != null && startedBoot >= 0 && nowBootCount >= 0) {
            startedBoot == nowBootCount
        } else {
            true
        }
        val monotonicContinuous = startedElapsed != null &&
            lastUpdatedElapsed != null &&
            nowElapsedRealtimeMs >= lastUpdatedElapsed &&
            nowElapsedRealtimeMs >= startedElapsed

        val isSameBoot = bootCountMatches && monotonicContinuous

        return if (isSameBoot) {
            val monotonicElapsedSinceStart = (nowElapsedRealtimeMs - startedElapsed).coerceAtLeast(0L)
            val monotonicDeltaSinceUpdate = (nowElapsedRealtimeMs - lastUpdatedElapsed).coerceAtLeast(0L)

            val remainingFromStart = totalDurationMs - monotonicElapsedSinceStart
            val remainingFromCheckpoint = lastKnownRemaining - monotonicDeltaSinceUpdate
            val remainingMs = minOf(remainingFromStart, remainingFromCheckpoint).coerceAtLeast(0L)

            val wallElapsedSinceStart = nowEpochMs - startedEpoch
            val wallDeltaSinceUpdate = nowEpochMs - lastUpdatedEpoch

            val anomalyType: ClockAnomalyType
            val anomalyReason: String?
            when {
                wallDeltaSinceUpdate < monotonicDeltaSinceUpdate - CLOCK_DRIFT_TOLERANCE_MS ||
                    wallElapsedSinceStart < monotonicElapsedSinceStart - CLOCK_DRIFT_TOLERANCE_MS -> {
                    anomalyType = ClockAnomalyType.CLOCK_MOVED_BACKWARD
                    anomalyReason =
                        "Device clock moved backward during active mock; monotonic timer enforced with zero extra time granted."
                }

                wallElapsedSinceStart > monotonicElapsedSinceStart + CLOCK_DRIFT_TOLERANCE_MS -> {
                    anomalyType = ClockAnomalyType.CLOCK_MOVED_FORWARD
                    anomalyReason =
                        "Device clock shifted forward during active mock; remaining duration continues tracking elapsed monotonic time."
                }

                else -> {
                    anomalyType = ClockAnomalyType.NONE
                    anomalyReason = null
                }
            }

            val usedSeconds = ((totalDurationMs - remainingMs) / 1_000L)
                .toInt()
                .coerceIn(0, attempt.durationSeconds)

            ClockRecoveryResult(
                remainingMs = remainingMs,
                isExpired = remainingMs <= 0L,
                elapsedUsedSeconds = usedSeconds,
                anomalyType = anomalyType,
                anomalyReason = anomalyReason,
            )
        } else {
            // Device rebooted (or monotonic counter reset). Never allow remaining time to exceed lastKnownRemaining.
            val wallRemaining = (deadlineEpoch - nowEpochMs).coerceAtLeast(0L)
            val wallBackwardDetected = nowEpochMs < lastUpdatedEpoch - CLOCK_DRIFT_TOLERANCE_MS

            val safeRemaining = if (wallBackwardDetected) {
                // Backward clock shift across reboot: subtract current boot uptime from last known remaining,
                // never granting extra time.
                (lastKnownRemaining - nowElapsedRealtimeMs.coerceAtLeast(0L)).coerceAtLeast(0L)
            } else {
                minOf(wallRemaining, lastKnownRemaining).coerceAtLeast(0L)
            }

            val anomalyType = if (wallBackwardDetected) {
                ClockAnomalyType.CLOCK_MOVED_BACKWARD
            } else if (safeRemaining < lastKnownRemaining && wallRemaining > lastKnownRemaining) {
                ClockAnomalyType.REBOOT_FALLBACK_CLAMPED
            } else {
                ClockAnomalyType.NONE
            }
            val anomalyReason = when (anomalyType) {
                ClockAnomalyType.CLOCK_MOVED_BACKWARD ->
                    "Device rebooted with backward wall-clock shift; remaining time clamped to last checkpoint."
                ClockAnomalyType.REBOOT_FALLBACK_CLAMPED ->
                    "Post-reboot remaining time clamped so no extra time is granted."
                else -> null
            }

            val usedSeconds = ((totalDurationMs - safeRemaining) / 1_000L)
                .toInt()
                .coerceIn(0, attempt.durationSeconds)

            ClockRecoveryResult(
                remainingMs = safeRemaining,
                isExpired = safeRemaining <= 0L,
                elapsedUsedSeconds = usedSeconds,
                anomalyType = anomalyType,
                anomalyReason = anomalyReason,
            )
        }
    }

    companion object {
        const val CLOCK_DRIFT_TOLERANCE_MS = 5_000L
    }
}

class GetRemainingTimeUseCase(
    private val clock: AppClock,
    private val policy: ClockRecoveryPolicy = ClockRecoveryPolicy(),
) {
    operator fun invoke(attempt: MockExamAttempt): ClockRecoveryResult =
        policy.evaluateRemainingTime(
            attempt = attempt,
            nowEpochMs = clock.nowEpochMs(),
            nowElapsedRealtimeMs = clock.elapsedRealtimeMs(),
            nowBootCount = clock.bootCount(),
        )
}
