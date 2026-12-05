package com.azanahmed.cadreprep.core.database

import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContentVisibilityPolicyTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var releaseContainer: TestAppContainer

    @Before
    fun setUp() {
        releaseContainer = TestAppContainer(
            prefsFile = File(tempFolder.newFolder(), "release_prefs.preferences_pb"),
            isDebugContentAllowed = false,
        )
    }

    @After
    fun tearDown() {
        releaseContainer.close()
    }

    @Test
    fun `release policy skips development question assets and exposes zero dev questions`() = runBlocking {
        val result = releaseContainer.seedImporter.ensureSeeded()
        assertFalse(result.debugSamplePackLoaded)
        assertEquals(0, result.questionImportedCount)

        // Catalog still loads cleanly for Directory & Taxonomy browsing
        assertEquals(6, releaseContainer.directoryRepository.getAllAuthorities().size)
        assertEquals(10, releaseContainer.directoryRepository.getSubjects().size)

        // Zero questions available in release mode when no production pack exists
        assertEquals(0, releaseContainer.questionRepository.observeAvailableQuestionCount().first())
    }

    @Test
    fun `release repository filters out non-production questions even if present in database`() = runBlocking {
        releaseContainer.seedImporter.ensureSeeded()

        val devQ = buildSyntheticQuestion(
            id = "hidden_under_review",
            statement = "Hidden draft question in release?",
            verification = VerificationStatus.UNDER_REVIEW,
            publication = PublicationStatus.UNPUBLISHED,
        )
        val prodQ = buildSyntheticQuestion(
            id = "visible_verified",
            statement = "Visible verified published question in release?",
            verification = VerificationStatus.VERIFIED,
            publication = PublicationStatus.PUBLISHED,
        )

        releaseContainer.database.questionDao().upsertQuestionPackBatch(
            questions = listOf(devQ.first, prodQ.first),
            options = devQ.second + prodQ.second,
            examLinks = emptyList(),
        )
        releaseContainer.bookmarkRepository.toggleBookmark("hidden_under_review")
        releaseContainer.bookmarkRepository.toggleBookmark("visible_verified")

        assertEquals(1, releaseContainer.questionRepository.observeAvailableQuestionCount().first())
        val matchingIds = releaseContainer.questionRepository.getMatchingQuestionIds(
            subjectIds = emptySet(),
            topicId = null,
            difficulty = null,
            examId = null,
            attemptFilter = AttemptFilter.ALL,
        )
        assertEquals(listOf("visible_verified"), matchingIds)

        assertNull(releaseContainer.questionRepository.getQuestionById("hidden_under_review"))
        assertNotNull(releaseContainer.questionRepository.getQuestionById("visible_verified"))

        val visibleBookmarks = releaseContainer.bookmarkRepository.observeBookmarks().first()
        assertEquals(listOf("visible_verified"), visibleBookmarks.map { it.questionId })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `release seed importer rejects production pack containing non-verified question`() = runBlocking {
        releaseContainer.seedImporter.ensureSeeded()
        val badPack = """
            {
              "packId": "bad_prod_pack",
              "seedVersion": 1,
              "packTier": "PRODUCTION",
              "questions": [
                {
                  "questionId": "bad_q1",
                  "statement": "Should fail in release mode?",
                  "options": [
                    {"optionId": "a", "label": "A", "text": "One", "orderIndex": 0},
                    {"optionId": "b", "label": "B", "text": "Two", "orderIndex": 1},
                    {"optionId": "c", "label": "C", "text": "Three", "orderIndex": 2},
                    {"optionId": "d", "label": "D", "text": "Four", "orderIndex": 3}
                  ],
                  "correctOptionId": "a",
                  "explanation": "Exp",
                  "distractorExplanation": "Dist",
                  "subjectId": "pak_studies",
                  "topicId": "pak_geography",
                  "difficulty": "EASY",
                  "sourceReference": "Ref",
                  "sourceTitle": "Title",
                  "verificationStatus": "UNDER_REVIEW",
                  "publicationStatus": "UNPUBLISHED",
                  "contentVersion": 1,
                  "createdAtEpochMs": 1760000000000,
                  "lastVerifiedAtEpochMs": 1760000000000
                }
              ]
            }
        """.trimIndent()
        releaseContainer.seedImporter.importQuestionPackFromJson(badPack, "bad.json")
        Unit
    }

    private fun buildSyntheticQuestion(
        id: String,
        statement: String,
        verification: VerificationStatus,
        publication: PublicationStatus,
    ): Pair<QuestionEntity, List<QuestionOptionEntity>> {
        val entity = QuestionEntity(
            questionId = id,
            statement = statement,
            correctOptionId = "a",
            explanation = "Explanation",
            distractorExplanation = "Distractor",
            subjectId = "pak_studies",
            topicId = "pak_geography",
            difficulty = Difficulty.EASY,
            language = "en",
            sourceReference = "Editorial Reference",
            sourceTitle = "Reference Title",
            sourceLocation = null,
            verificationStatus = verification,
            publicationStatus = publication,
            contentVersion = 1,
            createdAtEpochMs = 1_760_000_000_000L,
            lastVerifiedAtEpochMs = 1_760_000_000_000L,
            effectiveDateEpochMs = null,
            publishedAtEpochMs = null,
            reviewDueAtEpochMs = null,
            packId = "test_pack",
            normalizedStemHash = SeedImporter.normalizedStemSha256(statement),
        )
        val options = listOf("A", "B", "C", "D").mapIndexed { index, label ->
            QuestionOptionEntity(
                questionId = id,
                optionId = label.lowercase(),
                label = label,
                text = "Choice $label",
                orderIndex = index,
            )
        }
        return entity to options
    }
}
