package com.azanahmed.cadreprep.feature.mockexam.domain

import java.math.BigDecimal
import java.math.RoundingMode

class ScoreMockAttemptUseCase {

    operator fun invoke(detail: MockAttemptDetail): MockAttemptResult {
        val attempt = detail.attempt
        val questionsBySection = detail.questions.groupBy { it.sectionIndex }

        val orderedSections = detail.sections.sortedBy { it.orderIndex }
        val effectiveSections = if (orderedSections.isNotEmpty()) {
            orderedSections
        } else {
            listOf(
                MockAttemptSection(
                    sectionId = "default",
                    orderIndex = 0,
                    title = "Overall Paper",
                    questionCount = detail.questions.size,
                    positiveMarks = attempt.defaultPositiveMarks,
                    negativeMarks = attempt.defaultNegativeMarks,
                    unattemptedMarks = attempt.unattemptedMarks,
                ),
            )
        }

        var overallCorrect = 0
        var overallIncorrect = 0
        var overallUnanswered = 0
        var overallMarked = 0
        var overallPositive = BigDecimal.ZERO
        var overallNegative = BigDecimal.ZERO
        var overallUnattemptedMarks = BigDecimal.ZERO
        var overallMax = BigDecimal.ZERO

        val sectionScores = effectiveSections.map { section ->
            val sectionQuestions = if (orderedSections.isEmpty()) {
                detail.questions
            } else {
                questionsBySection[section.orderIndex].orEmpty()
            }

            var correct = 0
            var incorrect = 0
            var unanswered = 0
            var marked = 0

            sectionQuestions.forEach { item ->
                val ans = item.answer
                if (ans?.isMarkedForReview == true) {
                    marked++
                }
                val selected = ans?.selectedOptionId
                if (selected == null) {
                    unanswered++
                } else if (selected == item.question.correctOptionId) {
                    correct++
                } else {
                    incorrect++
                }
            }

            val totalSectionQuestions = sectionQuestions.size
            val answered = correct + incorrect
            val posEarned = section.positiveMarks.multiply(BigDecimal(correct))
            val negDeducted = section.negativeMarks.multiply(BigDecimal(incorrect))
            val unattTotal = section.unattemptedMarks.multiply(BigDecimal(unanswered))
            val net = posEarned.subtract(negDeducted).add(unattTotal)
            val max = section.positiveMarks.multiply(BigDecimal(totalSectionQuestions))

            overallCorrect += correct
            overallIncorrect += incorrect
            overallUnanswered += unanswered
            overallMarked += marked
            overallPositive = overallPositive.add(posEarned)
            overallNegative = overallNegative.add(negDeducted)
            overallUnattemptedMarks = overallUnattemptedMarks.add(unattTotal)
            overallMax = overallMax.add(max)

            MockAttemptSectionScore(
                sectionIndex = section.orderIndex,
                sectionTitle = section.title,
                totalQuestions = totalSectionQuestions,
                answeredCount = answered,
                correctCount = correct,
                incorrectCount = incorrect,
                unansweredCount = unanswered,
                markedForReviewCount = marked,
                positiveMarksRule = section.positiveMarks.scaled2(),
                negativeMarksRule = section.negativeMarks.scaled2(),
                positiveMarksEarned = posEarned.scaled2(),
                negativeMarksDeducted = negDeducted.scaled2(),
                unattemptedMarksTotal = unattTotal.scaled2(),
                netScore = net.scaled2(),
                maxScore = max.scaled2(),
                totalPercentage = calculatePercent(net, max),
                attemptedAccuracyPercentage = if (answered > 0) {
                    calculatePercent(BigDecimal(correct), BigDecimal(answered))
                } else {
                    null
                },
            )
        }

        val overallNet = overallPositive.subtract(overallNegative).add(overallUnattemptedMarks)
        val totalQuestions = detail.questions.size
        val answeredCount = overallCorrect + overallIncorrect
        val overallPct = calculatePercent(overallNet, overallMax)
        val attemptedAccuracyPct = if (answeredCount > 0) {
            calculatePercent(BigDecimal(overallCorrect), BigDecimal(answeredCount))
        } else {
            null
        }

        val passingPct = attempt.passingPercentage?.scaled2()
        val passStatus = if (passingPct == null) {
            MockPassStatus.NOT_CONFIGURED
        } else if (overallPct.compareTo(passingPct) >= 0) {
            MockPassStatus.PASSED
        } else {
            MockPassStatus.FAILED
        }

        val finalStatus = if (attempt.status.isSubmitted) attempt.status else MockAttemptStatus.SUBMITTED

        return MockAttemptResult(
            attemptId = attempt.attemptId,
            status = finalStatus,
            totalQuestions = totalQuestions,
            answeredCount = answeredCount,
            correctCount = overallCorrect,
            incorrectCount = overallIncorrect,
            unansweredCount = overallUnanswered,
            markedForReviewCount = overallMarked,
            positiveMarksEarned = overallPositive.scaled2(),
            negativeMarksDeducted = overallNegative.scaled2(),
            unattemptedMarksTotal = overallUnattemptedMarks.scaled2(),
            netScore = overallNet.scaled2(),
            maxScore = overallMax.scaled2(),
            overallPercentage = overallPct,
            attemptedAccuracyPercentage = attemptedAccuracyPct,
            passingPercentage = passingPct,
            passStatus = passStatus,
            timeUsedSeconds = attempt.timeUsedSeconds,
            durationSeconds = attempt.durationSeconds,
            sectionScores = sectionScores,
        )
    }

    private fun calculatePercent(numerator: BigDecimal, denominator: BigDecimal): BigDecimal {
        if (denominator.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.scaled2()
        }
        return numerator
            .multiply(HUNDRED)
            .divide(denominator, 4, RoundingMode.HALF_UP)
            .setScale(2, RoundingMode.HALF_UP)
    }

    private fun BigDecimal.scaled2(): BigDecimal = setScale(2, RoundingMode.HALF_UP)

    companion object {
        private val HUNDRED = BigDecimal("100")
    }
}
