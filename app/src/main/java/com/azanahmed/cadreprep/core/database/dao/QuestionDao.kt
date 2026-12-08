package com.azanahmed.cadreprep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionExamLinkEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionWithRelations
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.OwnerScope
import kotlinx.coroutines.flow.Flow

@Dao
interface QuestionDao {

    @Query(
        """
        SELECT COUNT(*) FROM questions q
        WHERE (:onlyVerifiedPublished = 0 OR (q.verification_status = 'VERIFIED' AND q.publication_status = 'PUBLISHED'))
          AND q.verification_status != 'RETIRED'
          AND q.publication_status != 'ARCHIVED'
        """,
    )
    fun observeAvailableQuestionCount(onlyVerifiedPublished: Boolean): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM questions q
        WHERE (:onlyVerifiedPublished = 0 OR (q.verification_status = 'VERIFIED' AND q.publication_status = 'PUBLISHED'))
          AND q.verification_status != 'RETIRED'
          AND q.publication_status != 'ARCHIVED'
          AND (:filterBySubject = 0 OR q.subject_id IN (:subjectIds))
          AND (:topicId IS NULL OR q.topic_id = :topicId)
          AND (:difficulty IS NULL OR q.difficulty = :difficulty)
          AND (:examId IS NULL OR EXISTS (
                SELECT 1 FROM question_exam_links l
                WHERE l.question_id = q.question_id AND l.exam_id = :examId
          ))
          AND (:attemptMode = 'ALL'
              OR (:attemptMode = 'UNATTEMPTED_ONLY' AND NOT EXISTS (
                    SELECT 1 FROM practice_answers pa
                    INNER JOIN practice_sessions ps ON ps.session_id = pa.session_id
                    WHERE ps.owner_id = :ownerId AND pa.question_id = q.question_id
              ))
              OR (:attemptMode = 'PREVIOUSLY_ATTEMPTED' AND EXISTS (
                    SELECT 1 FROM practice_answers pa
                    INNER JOIN practice_sessions ps ON ps.session_id = pa.session_id
                    WHERE ps.owner_id = :ownerId AND pa.question_id = q.question_id
              )))
        """,
    )
    fun observeMatchingQuestionCount(
        onlyVerifiedPublished: Boolean,
        filterBySubject: Boolean,
        subjectIds: List<String>,
        topicId: String?,
        difficulty: Difficulty?,
        examId: String?,
        attemptMode: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<Int>

    @Query(
        """
        SELECT q.question_id FROM questions q
        WHERE (:onlyVerifiedPublished = 0 OR (q.verification_status = 'VERIFIED' AND q.publication_status = 'PUBLISHED'))
          AND q.verification_status != 'RETIRED'
          AND q.publication_status != 'ARCHIVED'
          AND (:filterBySubject = 0 OR q.subject_id IN (:subjectIds))
          AND (:topicId IS NULL OR q.topic_id = :topicId)
          AND (:difficulty IS NULL OR q.difficulty = :difficulty)
          AND (:examId IS NULL OR EXISTS (
                SELECT 1 FROM question_exam_links l
                WHERE l.question_id = q.question_id AND l.exam_id = :examId
          ))
          AND (:attemptMode = 'ALL'
              OR (:attemptMode = 'UNATTEMPTED_ONLY' AND NOT EXISTS (
                    SELECT 1 FROM practice_answers pa
                    INNER JOIN practice_sessions ps ON ps.session_id = pa.session_id
                    WHERE ps.owner_id = :ownerId AND pa.question_id = q.question_id
              ))
              OR (:attemptMode = 'PREVIOUSLY_ATTEMPTED' AND EXISTS (
                    SELECT 1 FROM practice_answers pa
                    INNER JOIN practice_sessions ps ON ps.session_id = pa.session_id
                    WHERE ps.owner_id = :ownerId AND pa.question_id = q.question_id
              )))
        ORDER BY q.subject_id ASC, q.topic_id ASC, q.question_id ASC
        """,
    )
    suspend fun getMatchingQuestionIds(
        onlyVerifiedPublished: Boolean,
        filterBySubject: Boolean,
        subjectIds: List<String>,
        topicId: String?,
        difficulty: Difficulty?,
        examId: String?,
        attemptMode: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): List<String>

    @Transaction
    @Query("SELECT * FROM questions WHERE question_id IN (:questionIds)")
    suspend fun getQuestionsWithRelationsByIds(questionIds: List<String>): List<QuestionWithRelations>

    @Transaction
    @Query("SELECT * FROM questions WHERE question_id = :questionId")
    suspend fun getQuestionWithRelationsById(questionId: String): QuestionWithRelations?

    @Query("SELECT * FROM questions WHERE pack_id = :packId")
    suspend fun getQuestionsByPackId(packId: String): List<QuestionEntity>

    @Query("SELECT normalized_stem_hash FROM questions")
    suspend fun getAllNormalizedStemHashes(): List<String>

    @Query("SELECT question_id FROM questions WHERE normalized_stem_hash = :stemHash LIMIT 1")
    suspend fun findQuestionIdByStemHash(stemHash: String): String?

    @Query(
        """
        SELECT COUNT(*) FROM questions
        WHERE verification_status != 'VERIFIED' OR publication_status != 'PUBLISHED'
        """,
    )
    suspend fun countNonProductionQuestions(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertQuestionStrict(question: QuestionEntity)

    @Upsert
    suspend fun upsertQuestions(questions: List<QuestionEntity>)

    @Upsert
    suspend fun upsertQuestionOptions(options: List<QuestionOptionEntity>)

    @Upsert
    suspend fun upsertQuestionExamLinks(links: List<QuestionExamLinkEntity>)

    @Query("DELETE FROM question_options WHERE question_id = :questionId AND option_id NOT IN (:activeOptionIds)")
    suspend fun deleteStaleOptions(questionId: String, activeOptionIds: List<String>)

    @Query("DELETE FROM question_exam_links WHERE question_id = :questionId")
    suspend fun deleteExamLinksForQuestion(questionId: String)

    @Query(
        """
        UPDATE questions
        SET verification_status = 'RETIRED', publication_status = 'ARCHIVED'
        WHERE pack_id = :packId AND question_id NOT IN (:activeQuestionIds)
        """,
    )
    suspend fun retireMissingPackQuestions(packId: String, activeQuestionIds: List<String>)

    @Query(
        """
        UPDATE questions
        SET verification_status = 'RETIRED', publication_status = 'ARCHIVED'
        WHERE pack_id = :packId
        """,
    )
    suspend fun retireAllQuestionsInPack(packId: String)

    @Query(
        """
        DELETE FROM questions
        WHERE pack_id = :packId
          AND NOT EXISTS (SELECT 1 FROM practice_session_questions psq WHERE psq.question_id = questions.question_id)
          AND NOT EXISTS (SELECT 1 FROM practice_answers pa WHERE pa.question_id = questions.question_id)
          AND NOT EXISTS (SELECT 1 FROM mock_attempt_questions maq WHERE maq.question_id = questions.question_id)
          AND NOT EXISTS (SELECT 1 FROM mock_attempt_answers maa WHERE maa.question_id = questions.question_id)
          AND NOT EXISTS (SELECT 1 FROM bookmarks b WHERE b.question_id = questions.question_id)
          AND NOT EXISTS (SELECT 1 FROM question_reports qr WHERE qr.question_id = questions.question_id)
          AND NOT EXISTS (SELECT 1 FROM question_attempt_events qae WHERE qae.question_id = questions.question_id)
          AND NOT EXISTS (SELECT 1 FROM user_progress up WHERE up.question_id = questions.question_id)
          AND NOT EXISTS (SELECT 1 FROM daily_challenge_questions dcq WHERE dcq.question_id = questions.question_id)
        """,
    )
    suspend fun deleteUnreferencedQuestionsInPack(packId: String): Int

    @Transaction
    suspend fun upsertQuestionPackBatch(
        questions: List<QuestionEntity>,
        options: List<QuestionOptionEntity>,
        examLinks: List<QuestionExamLinkEntity>,
    ) {
        if (questions.isEmpty()) return
        upsertQuestions(questions)
        val optionsByQuestion = options.groupBy { it.questionId }
        val linksByQuestion = examLinks.groupBy { it.questionId }
        questions.forEach { q ->
            val qOptions = optionsByQuestion[q.questionId].orEmpty()
            if (qOptions.isNotEmpty()) {
                deleteStaleOptions(q.questionId, qOptions.map { it.optionId })
            }
            deleteExamLinksForQuestion(q.questionId)
            val qLinks = linksByQuestion[q.questionId].orEmpty()
            if (qLinks.isNotEmpty()) {
                upsertQuestionExamLinks(qLinks)
            }
        }
        if (options.isNotEmpty()) {
            upsertQuestionOptions(options)
        }
    }
}
