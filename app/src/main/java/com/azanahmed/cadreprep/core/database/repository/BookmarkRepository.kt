package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.dao.QuestionDao
import com.azanahmed.cadreprep.core.model.BookmarkEntry
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface BookmarkRepository {
    fun observeBookmarks(): Flow<List<BookmarkEntry>>

    fun observeBookmarkedQuestionIds(): Flow<Set<String>>

    fun observeBookmarkCount(): Flow<Int>

    suspend fun toggleBookmark(questionId: String): Boolean

    suspend fun removeBookmark(questionId: String)
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomBookmarkRepository(
    private val interactionDao: InteractionDao,
    private val isDebugContentAllowed: Boolean,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
    private val questionDao: QuestionDao? = null,
    private val syncOutboxWriter: SyncOutboxWriter? = null,
) : BookmarkRepository {

    private val onlyVerifiedPublished: Boolean
        get() = !isDebugContentAllowed

    private fun ownerIdFlow(): Flow<String> =
        activeOwnerProvider?.activeOwnerId ?: flowOf(OwnerScope.GUEST_OWNER_ID)

    private suspend fun currentOwnerId(): String =
        activeOwnerProvider?.ensureInitialized() ?: OwnerScope.GUEST_OWNER_ID

    override fun observeBookmarks(): Flow<List<BookmarkEntry>> =
        ownerIdFlow()
            .flatMapLatest { ownerId ->
                interactionDao.observeBookmarksWithQuestions(ownerId)
            }
            .map { entries ->
                entries
                    .mapNotNull { it.toDomain() }
                    .filter { !onlyVerifiedPublished || it.question.isProductionApproved }
            }
            .flowOn(dispatchers.io)

    override fun observeBookmarkedQuestionIds(): Flow<Set<String>> =
        observeBookmarks()
            .map { entries -> entries.map { it.questionId }.toSet() }
            .flowOn(dispatchers.io)

    override fun observeBookmarkCount(): Flow<Int> =
        observeBookmarks()
            .map { it.size }
            .flowOn(dispatchers.io)

    override suspend fun toggleBookmark(questionId: String): Boolean =
        withContext(dispatchers.io) {
            val ownerId = currentOwnerId()
            val now = clock.nowEpochMs()
            val isNowBookmarked = interactionDao.toggleBookmark(
                questionId = questionId,
                nowEpochMs = now,
                ownerId = ownerId,
            )
            val entity = interactionDao.getBookmarkEntity(ownerId = ownerId, questionId = questionId)
            if (entity != null && syncOutboxWriter != null) {
                val isProd = questionDao?.getQuestionWithRelationsById(questionId)
                    ?.toDomain()
                    ?.isProductionApproved == true
                syncOutboxWriter.enqueueBookmark(
                    ownerId = ownerId,
                    entity = entity,
                    isProductionApproved = isProd,
                )
            }
            isNowBookmarked
        }

    override suspend fun removeBookmark(questionId: String) {
        withContext(dispatchers.io) {
            val ownerId = currentOwnerId()
            val now = clock.nowEpochMs()
            interactionDao.softDeleteBookmark(
                questionId = questionId,
                ownerId = ownerId,
                nowEpochMs = now,
            )
            val entity = interactionDao.getBookmarkEntity(ownerId = ownerId, questionId = questionId)
            if (entity != null && syncOutboxWriter != null) {
                val isProd = questionDao?.getQuestionWithRelationsById(questionId)
                    ?.toDomain()
                    ?.isProductionApproved == true
                syncOutboxWriter.enqueueBookmark(
                    ownerId = ownerId,
                    entity = entity,
                    isProductionApproved = isProd,
                )
            }
        }
    }
}
