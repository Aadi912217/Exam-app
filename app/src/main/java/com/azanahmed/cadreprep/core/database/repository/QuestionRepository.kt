package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.QuestionDao
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

interface QuestionRepository {
    val isDebugContentAllowed: Boolean

    fun observeAvailableQuestionCount(): Flow<Int>

    fun observeMatchingQuestionCount(
        subjectIds: Set<String>,
        topicId: String?,
        difficulty: Difficulty?,
        examId: String?,
        attemptFilter: AttemptFilter,
    ): Flow<Int>

    suspend fun getMatchingQuestionIds(
        subjectIds: Set<String>,
        topicId: String?,
        difficulty: Difficulty?,
        examId: String?,
        attemptFilter: AttemptFilter,
    ): List<String>

    suspend fun getQuestionsByIds(questionIds: List<String>): List<Question>

    suspend fun getQuestionById(questionId: String): Question?
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomQuestionRepository(
    private val questionDao: QuestionDao,
    private val seedImporter: SeedImporter,
    private val dispatchers: AppDispatchers,
    override val isDebugContentAllowed: Boolean,
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
) : QuestionRepository {

    private val onlyVerifiedPublished: Boolean
        get() = !isDebugContentAllowed

    private fun ownerIdFlow(): Flow<String> =
        activeOwnerProvider?.activeOwnerId ?: flowOf(OwnerScope.GUEST_OWNER_ID)

    private suspend fun currentOwnerId(): String =
        activeOwnerProvider?.ensureInitialized() ?: OwnerScope.GUEST_OWNER_ID

    override fun observeAvailableQuestionCount(): Flow<Int> = flow {
        seedImporter.ensureSeeded()
        emitAll(questionDao.observeAvailableQuestionCount(onlyVerifiedPublished))
    }.flowOn(dispatchers.io)

    override fun observeMatchingQuestionCount(
        subjectIds: Set<String>,
        topicId: String?,
        difficulty: Difficulty?,
        examId: String?,
        attemptFilter: AttemptFilter,
    ): Flow<Int> = flow {
        seedImporter.ensureSeeded()
        val filterBySubject = subjectIds.isNotEmpty()
        val safeSubjectIds = if (filterBySubject) subjectIds.toList() else DUMMY_SUBJECT_LIST
        emitAll(
            ownerIdFlow().flatMapLatest { ownerId ->
                questionDao.observeMatchingQuestionCount(
                    onlyVerifiedPublished = onlyVerifiedPublished,
                    filterBySubject = filterBySubject,
                    subjectIds = safeSubjectIds,
                    topicId = topicId,
                    difficulty = difficulty,
                    examId = examId,
                    attemptMode = attemptFilter.name,
                    ownerId = ownerId,
                )
            },
        )
    }.flowOn(dispatchers.io)

    override suspend fun getMatchingQuestionIds(
        subjectIds: Set<String>,
        topicId: String?,
        difficulty: Difficulty?,
        examId: String?,
        attemptFilter: AttemptFilter,
    ): List<String> = withContext(dispatchers.io) {
        seedImporter.ensureSeeded()
        val ownerId = currentOwnerId()
        val filterBySubject = subjectIds.isNotEmpty()
        val safeSubjectIds = if (filterBySubject) subjectIds.toList() else DUMMY_SUBJECT_LIST
        questionDao.getMatchingQuestionIds(
            onlyVerifiedPublished = onlyVerifiedPublished,
            filterBySubject = filterBySubject,
            subjectIds = safeSubjectIds,
            topicId = topicId,
            difficulty = difficulty,
            examId = examId,
            attemptMode = attemptFilter.name,
            ownerId = ownerId,
        )
    }

    override suspend fun getQuestionsByIds(questionIds: List<String>): List<Question> =
        withContext(dispatchers.io) {
            if (questionIds.isEmpty()) return@withContext emptyList()
            seedImporter.ensureSeeded()
            val byId = LinkedHashMap<String, Question>(questionIds.size)
            questionIds.distinct().chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                questionDao.getQuestionsWithRelationsByIds(chunk)
                    .map { it.toDomain() }
                    .filter { !onlyVerifiedPublished || it.isProductionApproved }
                    .forEach { question ->
                        byId[question.questionId] = question
                    }
            }
            questionIds.mapNotNull { byId[it] }
        }

    override suspend fun getQuestionById(questionId: String): Question? =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            val question = questionDao.getQuestionWithRelationsById(questionId)?.toDomain()
                ?: return@withContext null
            if (onlyVerifiedPublished && !question.isProductionApproved) {
                null
            } else {
                question
            }
        }

    companion object {
        private val DUMMY_SUBJECT_LIST = listOf("__none__")
        private const val SQLITE_BIND_CHUNK_SIZE = 500
    }
}
