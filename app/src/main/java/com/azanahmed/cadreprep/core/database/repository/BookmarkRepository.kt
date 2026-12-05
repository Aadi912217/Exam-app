package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.model.BookmarkEntry
import kotlinx.coroutines.flow.Flow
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

class RoomBookmarkRepository(
    private val interactionDao: InteractionDao,
    private val isDebugContentAllowed: Boolean,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) : BookmarkRepository {

    private val onlyVerifiedPublished: Boolean
        get() = !isDebugContentAllowed

    override fun observeBookmarks(): Flow<List<BookmarkEntry>> =
        interactionDao.observeBookmarksWithQuestions()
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
            interactionDao.toggleBookmark(questionId, clock.nowEpochMs())
        }

    override suspend fun removeBookmark(questionId: String) {
        withContext(dispatchers.io) {
            interactionDao.deleteBookmark(questionId)
        }
    }
}
