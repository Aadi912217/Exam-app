package com.azanahmed.cadreprep.core.domain

import com.azanahmed.cadreprep.core.database.repository.QuestionAttemptInput
import com.azanahmed.cadreprep.core.database.repository.QuestionProgressRepository

class RecordQuestionAttemptUseCase(
    private val questionProgressRepository: QuestionProgressRepository,
) {
    suspend operator fun invoke(input: QuestionAttemptInput) {
        questionProgressRepository.recordAttempt(input)
    }
}

class RebuildUserProgressUseCase(
    private val questionProgressRepository: QuestionProgressRepository,
) {
    suspend operator fun invoke(): Int = questionProgressRepository.rebuildAllUserProgress()
}
