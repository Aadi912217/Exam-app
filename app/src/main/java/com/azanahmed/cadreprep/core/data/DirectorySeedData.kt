package com.azanahmed.cadreprep.core.data

import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.OfficialSourceReference
import com.azanahmed.cadreprep.core.model.PatternVerificationStatus

object DirectorySeedData {

    private const val UNVERIFIED_PATTERN_MESSAGE =
        "Examination pattern information will be added after official-source verification."

    val authorities: List<ExaminationAuthority> = listOf(
        ExaminationAuthority(
            id = "fpsc",
            shortName = "FPSC",
            fullName = "Federal Public Service Commission",
            category = ExamCategory.FEDERAL,
            classificationLabel = "Federal Recruitment Authority",
            isOfficialCommission = true,
            summary = "Constitutional federal body conducting general recruitment and competitive screening for federal ministries, divisions, and departments across Pakistan.",
            officialSources = listOf(
                OfficialSourceReference(
                    label = "FPSC Official Portal",
                    url = "https://www.fpsc.gov.pk",
                    description = "Official advertisements, general recruitment notices, and syllabus circulars.",
                ),
            ),
            verificationNotice = UNVERIFIED_PATTERN_MESSAGE,
        ),
        ExaminationAuthority(
            id = "ppsc",
            shortName = "PPSC",
            fullName = "Punjab Public Service Commission",
            category = ExamCategory.PUNJAB,
            classificationLabel = "Provincial Public Service Commission",
            isOfficialCommission = true,
            summary = "Provincial recruitment authority managing screening tests and merit selections for civil and departmental posts in the Government of Punjab.",
            officialSources = listOf(
                OfficialSourceReference(
                    label = "PPSC Official Portal",
                    url = "https://www.ppsc.gop.pk",
                    description = "Official Punjab recruitment advertisements, schedules, and candidate instructions.",
                ),
            ),
            verificationNotice = UNVERIFIED_PATTERN_MESSAGE,
        ),
        ExaminationAuthority(
            id = "nts",
            shortName = "NTS",
            fullName = "National Testing Service",
            category = ExamCategory.TESTING_AGENCIES,
            classificationLabel = "National Testing Agency",
            isOfficialCommission = false,
            summary = "National testing organization administering standardized recruitment, screening, and aptitude tests for public-sector and partner institutions.",
            officialSources = listOf(
                OfficialSourceReference(
                    label = "NTS Official Portal",
                    url = "https://www.nts.org.pk",
                    description = "Official test announcements, candidate portals, and test-specific outlines.",
                ),
            ),
            verificationNotice = UNVERIFIED_PATTERN_MESSAGE,
        ),
        ExaminationAuthority(
            id = "etea",
            shortName = "ETEA",
            fullName = "Educational Testing and Evaluation Agency",
            category = ExamCategory.TESTING_AGENCIES,
            classificationLabel = "Testing & Evaluation Agency (KP)",
            isOfficialCommission = false,
            summary = "Testing and evaluation agency conducting recruitment screening and aptitude assessments across Khyber Pakhtunkhwa public departments.",
            officialSources = listOf(
                OfficialSourceReference(
                    label = "ETEA Official Portal",
                    url = "https://etea.edu.pk",
                    description = "Official ETEA recruitment projects, roll-number notices, and instructions.",
                ),
            ),
            verificationNotice = UNVERIFIED_PATTERN_MESSAGE,
        ),
        ExaminationAuthority(
            id = "kppsc",
            shortName = "KPPSC",
            fullName = "Khyber Pakhtunkhwa Public Service Commission",
            category = ExamCategory.KHYBER_PAKHTUNKHWA,
            classificationLabel = "Provincial Public Service Commission",
            isOfficialCommission = true,
            summary = "Provincial public service commission responsible for competitive and general recruitment for Khyber Pakhtunkhwa government cadres.",
            officialSources = listOf(
                OfficialSourceReference(
                    label = "KPPSC Official Portal",
                    url = "https://www.kppsc.gov.pk",
                    description = "Official KPPSC advertisements, syllabus notices, and selection updates.",
                ),
            ),
            verificationNotice = UNVERIFIED_PATTERN_MESSAGE,
        ),
        ExaminationAuthority(
            id = "gb_recruitment",
            shortName = "GB Recruitment",
            fullName = "Gilgit-Baltistan Recruitment",
            category = ExamCategory.GILGIT_BALTISTAN,
            classificationLabel = "Regional Recruitment Category",
            isOfficialCommission = false,
            summary = "Regional preparation category covering Gilgit-Baltistan departmental recruitment, federal seats allocated to Gilgit-Baltistan, and regional testing agency drives. This is a preparation category rather than a single public service commission.",
            officialSources = listOf(
                OfficialSourceReference(
                    label = "Government of Gilgit-Baltistan",
                    url = "https://gilgitbaltistan.gov.pk",
                    description = "Official regional government announcements and departmental portals.",
                ),
                OfficialSourceReference(
                    label = "Gilgit-Baltistan Testing Service (GBTS)",
                    url = "https://gbts.pmrugb.gov.pk",
                    description = "Official GB regional testing announcements and candidate notices.",
                ),
                OfficialSourceReference(
                    label = "FPSC Federal / GB Quota Portal",
                    url = "https://www.fpsc.gov.pk",
                    description = "Federal recruitment announcements including regional quota allocations.",
                ),
            ),
            verificationNotice = UNVERIFIED_PATTERN_MESSAGE,
        ),
    )

    val examProfiles: List<ExamProfileSummary> = listOf(
        ExamProfileSummary(
            id = "fpsc_general_recruitment",
            authorityId = "fpsc",
            title = "FPSC General Recruitment Preparation",
            categoryTag = "Federal General Cadre",
            targetCandidates = "Graduates & BPS-16/17 Federal Applicants",
            description = "Structured preparation track covering foundational federal screening subjects and general ability domains.",
            preparationFocusAreas = listOf(
                "English Grammar & Vocabulary",
                "Pakistan Studies",
                "General Knowledge & Current Affairs",
                "Islamic Studies",
                "Basic Mathematics & Everyday Science",
            ),
            patternVerificationStatus = PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
            officialSourceUrl = "https://www.fpsc.gov.pk",
        ),
        ExamProfileSummary(
            id = "ppsc_general_recruitment",
            authorityId = "ppsc",
            title = "PPSC General Recruitment Preparation",
            categoryTag = "Provincial General Cadre",
            targetCandidates = "Graduates & Punjab Departmental Applicants",
            description = "Core general ability and multidisciplinary preparation category for Punjab recruitment pathways.",
            preparationFocusAreas = listOf(
                "General Knowledge & Pakistan Studies",
                "English & Basic Mathematics",
                "Computer Knowledge",
                "Everyday Science & Islamic Studies",
                "Current Affairs",
            ),
            patternVerificationStatus = PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
            officialSourceUrl = "https://www.ppsc.gop.pk",
        ),
        ExamProfileSummary(
            id = "nts_aptitude_recruitment",
            authorityId = "nts",
            title = "NTS Recruitment & Aptitude Preparation",
            categoryTag = "Standardized Testing",
            targetCandidates = "Clerical, Administrative & Aptitude Candidates",
            description = "Balanced aptitude and general recruitment preparation aligned with standardized testing subject areas.",
            preparationFocusAreas = listOf(
                "Analytical Reasoning",
                "Basic Mathematics (Quantitative)",
                "English Grammar & Vocabulary",
                "General Knowledge & Pakistan Studies",
            ),
            patternVerificationStatus = PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
            officialSourceUrl = "https://www.nts.org.pk",
        ),
        ExamProfileSummary(
            id = "etea_screening_recruitment",
            authorityId = "etea",
            title = "ETEA Recruitment & Screening Preparation",
            categoryTag = "KP Testing & Screening",
            targetCandidates = "Teaching, Clerical, Police & Departmental Applicants",
            description = "Preparation track tailored for ETEA general screening and foundational subject mastery.",
            preparationFocusAreas = listOf(
                "English Grammar & Comprehension",
                "Pakistan Studies & Islamic Studies",
                "Everyday Science & Computer Knowledge",
                "Basic Mathematics & Analytical Reasoning",
            ),
            patternVerificationStatus = PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
            officialSourceUrl = "https://etea.edu.pk",
        ),
        ExamProfileSummary(
            id = "kppsc_general_recruitment",
            authorityId = "kppsc",
            title = "KPPSC General Ability Preparation",
            categoryTag = "Provincial General Cadre",
            targetCandidates = "KP Provincial Cadre & Screening Applicants",
            description = "Preparation category for KP provincial screening and general recruitment examinations.",
            preparationFocusAreas = listOf(
                "General Knowledge & Current Affairs",
                "Pakistan Studies & Islamic Studies",
                "English Grammar & Vocabulary",
                "Everyday Science",
            ),
            patternVerificationStatus = PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
            officialSourceUrl = "https://www.kppsc.gov.pk",
        ),
        ExamProfileSummary(
            id = "gb_regional_recruitment",
            authorityId = "gb_recruitment",
            title = "Gilgit-Baltistan Regional Recruitment Prep",
            categoryTag = "Regional Recruitment Category",
            targetCandidates = "GB Departmental, Police, Teaching & Clerical Applicants",
            description = "Dedicated preparation category for Gilgit-Baltistan candidates preparing for regional testing drives and federal quota posts.",
            preparationFocusAreas = listOf(
                "Pakistan Studies & Regional General Knowledge",
                "English Grammar & Vocabulary",
                "Islamic Studies & Everyday Science",
                "Computer Knowledge & Basic Mathematics",
            ),
            patternVerificationStatus = PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
            officialSourceUrl = "https://gbts.pmrugb.gov.pk",
        ),
    )

    val coreSubjectNames: List<String> = listOf(
        "Pakistan Studies",
        "English Grammar",
        "English Vocabulary",
        "General Knowledge",
        "Islamic Studies",
        "Basic Mathematics",
        "Computer Knowledge",
        "Everyday Science",
        "Analytical Reasoning",
        "Current Affairs",
    )
}
