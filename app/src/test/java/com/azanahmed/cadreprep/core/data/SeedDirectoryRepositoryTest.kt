package com.azanahmed.cadreprep.core.data

import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.PatternVerificationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedDirectoryRepositoryTest {

    private val repository = SeedDirectoryRepository()

    @Test
    fun `all initial authorities are present with verified urls and unverified patterns`() {
        val authorities = repository.getAllAuthorities()
        val ids = authorities.map { it.id }.toSet()

        assertEquals(
            setOf("fpsc", "ppsc", "nts", "etea", "kppsc", "gb_recruitment"),
            ids,
        )
        authorities.forEach { authority ->
            assertTrue(authority.officialSources.isNotEmpty())
            authority.officialSources.forEach { ref ->
                assertTrue(ref.url.startsWith("https://"))
            }
            assertEquals(
                "Examination pattern information will be added after official-source verification.",
                authority.verificationNotice,
            )
        }
    }

    @Test
    fun `gilgit baltistan entry is explicitly classified as regional recruitment category`() {
        val gb = repository.getAuthorityById("gb_recruitment")
        assertNotNull(gb)
        assertFalse(gb!!.isOfficialCommission)
        assertEquals(ExamCategory.GILGIT_BALTISTAN, gb.category)
        assertEquals("Regional Recruitment Category", gb.classificationLabel)
    }

    @Test
    fun `searchAuthorities and category filtering return accurate results`() {
        val federal = repository.searchAuthorities("", ExamCategory.FEDERAL)
        assertEquals(listOf("fpsc"), federal.map { it.id })

        val agencies = repository.searchAuthorities("", ExamCategory.TESTING_AGENCIES)
        assertEquals(setOf("nts", "etea"), agencies.map { it.id }.toSet())

        val eteaQuery = repository.searchAuthorities("ETEA", null)
        assertEquals(listOf("etea"), eteaQuery.map { it.id })

        val emptySearch = repository.searchAuthorities("nonexistent_exam_xyz", null)
        assertTrue(emptySearch.isEmpty())
    }

    @Test
    fun `all preparation profiles keep patternVerificationStatus unverified in phase 1`() {
        val profiles = repository.getAllExamProfiles()
        assertEquals(6, profiles.size)
        profiles.forEach { profile ->
            assertEquals(
                PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
                profile.patternVerificationStatus,
            )
        }
    }
}
