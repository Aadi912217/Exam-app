package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.dao.QuestionDao
import com.azanahmed.cadreprep.core.database.entity.QuestionReportEntity
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.QuestionReport
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import com.azanahmed.cadreprep.core.model.ReportLocalStatus
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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

@OptIn(ExperimentalCoroutinesApi::class)
class RoomQuestionReportRepository(
    private val interactionDao: InteractionDao,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
    private val questionDao: QuestionDao? = null,
    private val syncOutboxWriter: SyncOutboxWriter? = null,
) : QuestionReportRepository {

    private fun ownerIdFlow(): Flow<String> =
        activeOwnerProvider?.activeOwnerId ?: flowOf(OwnerScope.GUEST_OWNER_ID)

    private suspend fun currentOwnerId(): String =
        activeOwnerProvider?.ensureInitialized() ?: OwnerScope.GUEST_OWNER_ID

    override fun observeReports(): Flow<List<QuestionReport>> =
        ownerIdFlow()
            .flatMapLatest { ownerId ->
                interactionDao.observeQuestionReports(ownerId)
            }
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun submitReport(
        questionId: String,
        contentVersion: Int,
        reason: QuestionReportReason,
        details: String,
    ): Result<QuestionReport> = withContext(dispatchers.io) {
        runCatching {
            val ownerId = currentOwnerId()
            val sanitizedDetails = details.trim()
            require(sanitizedDetails.length <= QuestionReport.MAX_DETAILS_LENGTH) {
                "Report details must be ${QuestionReport.MAX_DETAILS_LENGTH} characters or fewer."
            }
            val alreadyExists = interactionDao.existsMatchingReport(
                questionId = questionId,
                reportType = reason,
                contentVersion = contentVersion,
                ownerId = ownerId,
            )
            if (alreadyExists) {
                throw DuplicateQuestionReportException(
                    "You have already submitted a local report for this issue on this question version.",
                )
            }
            val now = clock.nowEpochMs()
            val entity = QuestionReportEntity(
                reportId = UUID.randomUUID().toString(),
                questionId = questionId,
                contentVersion = contentVersion,
                reportType = reason,
                details = sanitizedDetails,
                createdAtEpochMs = now,
                localStatus = ReportLocalStatus.QUEUED_LOCAL,
                ownerId = ownerId,
                updatedAtEpochMs = now,
            )
            val inserted = interactionDao.insertQuestionReport(entity)
            check(inserted != -1L) { "Failed to save question report locally." }
            if (syncOutboxWriter != null) {
                val isProd = questionDao?.getQuestionWithRelationsById(questionId)
                    ?.toDomain()
                    ?.isProductionApproved == true
                syncOutboxWriter.enqueueQuestionReport(
                    ownerId = ownerId,
                    entity = entity,
                    isProductionApproved = isProd,
                )
            }
            entity.toDomain()
        }
    }
}
