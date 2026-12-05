package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.entity.QuestionReportEntity
import com.azanahmed.cadreprep.core.model.QuestionReport
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import com.azanahmed.cadreprep.core.model.ReportLocalStatus
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class DuplicateQuestionReportException(message: String) : IllegalStateException(message)

interface QuestionReportRepository {
    fun observeReports(): Flow<List<QuestionReport>>

    suspend fun submitReport(
        questionId: String,
        contentVersion: Int,
        reason: QuestionReportReason,
        details: String,
    ): Result<QuestionReport>
}

class RoomQuestionReportRepository(
    private val interactionDao: InteractionDao,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) : QuestionReportRepository {

    override fun observeReports(): Flow<List<QuestionReport>> =
        interactionDao.observeQuestionReports()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun submitReport(
        questionId: String,
        contentVersion: Int,
        reason: QuestionReportReason,
        details: String,
    ): Result<QuestionReport> = withContext(dispatchers.io) {
        runCatching {
            val sanitizedDetails = details.trim()
            require(sanitizedDetails.length <= QuestionReport.MAX_DETAILS_LENGTH) {
                "Report details must be ${QuestionReport.MAX_DETAILS_LENGTH} characters or fewer."
            }
            val alreadyExists = interactionDao.existsMatchingReport(
                questionId = questionId,
                reportType = reason,
                contentVersion = contentVersion,
            )
            if (alreadyExists) {
                throw DuplicateQuestionReportException(
                    "You have already submitted a local report for this issue on this question version.",
                )
            }
            val entity = QuestionReportEntity(
                reportId = UUID.randomUUID().toString(),
                questionId = questionId,
                contentVersion = contentVersion,
                reportType = reason,
                details = sanitizedDetails,
                createdAtEpochMs = clock.nowEpochMs(),
                localStatus = ReportLocalStatus.QUEUED_LOCAL,
            )
            val inserted = interactionDao.insertQuestionReport(entity)
            check(inserted != -1L) { "Failed to save question report locally." }
            entity.toDomain()
        }
    }
}
