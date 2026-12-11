package com.azanahmed.cadreprep.core.database.converter

import androidx.room.TypeConverter
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.PatternVerificationStatus
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.QuestionMappingType
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import com.azanahmed.cadreprep.core.model.ReportLocalStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintPublicationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus

class DatabaseConverters {

    @TypeConverter
    fun fromExamCategory(value: ExamCategory): String = value.name

    @TypeConverter
    fun toExamCategory(value: String): ExamCategory =
        runCatching { ExamCategory.valueOf(value) }.getOrDefault(ExamCategory.FEDERAL)

    @TypeConverter
    fun fromPatternVerificationStatus(value: PatternVerificationStatus): String = value.name

    @TypeConverter
    fun toPatternVerificationStatus(value: String): PatternVerificationStatus =
        runCatching { PatternVerificationStatus.valueOf(value) }
            .getOrDefault(PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE)

    @TypeConverter
    fun fromDifficulty(value: Difficulty): String = value.name

    @TypeConverter
    fun toDifficulty(value: String): Difficulty =
        runCatching { Difficulty.valueOf(value) }.getOrDefault(Difficulty.MEDIUM)

    @TypeConverter
    fun fromVerificationStatus(value: VerificationStatus): String = value.name

    @TypeConverter
    fun toVerificationStatus(value: String): VerificationStatus =
        runCatching { VerificationStatus.valueOf(value) }
            .getOrDefault(VerificationStatus.UNDER_REVIEW)

    @TypeConverter
    fun fromPublicationStatus(value: PublicationStatus): String = value.name

    @TypeConverter
    fun toPublicationStatus(value: String): PublicationStatus =
        runCatching { PublicationStatus.valueOf(value) }
            .getOrDefault(PublicationStatus.UNPUBLISHED)

    @TypeConverter
    fun fromQuestionMappingType(value: QuestionMappingType): String = value.name

    @TypeConverter
    fun toQuestionMappingType(value: String): QuestionMappingType =
        runCatching { QuestionMappingType.valueOf(value) }
            .getOrDefault(QuestionMappingType.GENERAL_PREP)

    @TypeConverter
    fun fromPracticeMode(value: PracticeMode): String = value.name

    @TypeConverter
    fun toPracticeMode(value: String): PracticeMode =
        runCatching { PracticeMode.valueOf(value) }.getOrDefault(PracticeMode.SUBJECT)

    @TypeConverter
    fun fromFeedbackMode(value: FeedbackMode): String = value.name

    @TypeConverter
    fun toFeedbackMode(value: String): FeedbackMode =
        runCatching { FeedbackMode.valueOf(value) }.getOrDefault(FeedbackMode.IMMEDIATE)

    @TypeConverter
    fun fromDifficultyFilter(value: DifficultyFilter): String = value.name

    @TypeConverter
    fun toDifficultyFilter(value: String): DifficultyFilter =
        runCatching { DifficultyFilter.valueOf(value) }.getOrDefault(DifficultyFilter.MIXED)

    @TypeConverter
    fun fromAttemptFilter(value: AttemptFilter): String = value.name

    @TypeConverter
    fun toAttemptFilter(value: String): AttemptFilter =
        runCatching { AttemptFilter.valueOf(value) }.getOrDefault(AttemptFilter.ALL)

    @TypeConverter
    fun fromPracticeSessionStatus(value: PracticeSessionStatus): String = value.name

    @TypeConverter
    fun toPracticeSessionStatus(value: String): PracticeSessionStatus =
        runCatching { PracticeSessionStatus.valueOf(value) }
            .getOrDefault(PracticeSessionStatus.IN_PROGRESS)

    @TypeConverter
    fun fromQuestionReportReason(value: QuestionReportReason): String = value.name

    @TypeConverter
    fun toQuestionReportReason(value: String): QuestionReportReason =
        runCatching { QuestionReportReason.valueOf(value) }
            .getOrDefault(QuestionReportReason.OTHER)

    @TypeConverter
    fun fromReportLocalStatus(value: ReportLocalStatus): String = value.name

    @TypeConverter
    fun toReportLocalStatus(value: String): ReportLocalStatus =
        runCatching { ReportLocalStatus.valueOf(value) }
            .getOrDefault(ReportLocalStatus.QUEUED_LOCAL)

    @TypeConverter
    fun fromMockBlueprintType(value: MockBlueprintType): String = value.name

    @TypeConverter
    fun toMockBlueprintType(value: String): MockBlueprintType =
        runCatching { MockBlueprintType.valueOf(value) }
            .getOrDefault(MockBlueprintType.CUSTOM_SIMULATION)

    @TypeConverter
    fun fromMockBlueprintVerificationStatus(value: MockBlueprintVerificationStatus): String = value.name

    @TypeConverter
    fun toMockBlueprintVerificationStatus(value: String): MockBlueprintVerificationStatus =
        runCatching { MockBlueprintVerificationStatus.valueOf(value) }
            .getOrDefault(MockBlueprintVerificationStatus.UNVERIFIED)

    @TypeConverter
    fun fromMockBlueprintPublicationStatus(value: MockBlueprintPublicationStatus): String = value.name

    @TypeConverter
    fun toMockBlueprintPublicationStatus(value: String): MockBlueprintPublicationStatus =
        runCatching { MockBlueprintPublicationStatus.valueOf(value) }
            .getOrDefault(MockBlueprintPublicationStatus.DRAFT)

    @TypeConverter
    fun fromMockAttemptStatus(value: MockAttemptStatus): String = value.name

    @TypeConverter
    fun toMockAttemptStatus(value: String): MockAttemptStatus =
        runCatching { MockAttemptStatus.valueOf(value) }
            .getOrDefault(MockAttemptStatus.IN_PROGRESS)

    @TypeConverter
    fun fromAttemptSourceType(value: com.azanahmed.cadreprep.core.model.AttemptSourceType): String = value.name

    @TypeConverter
    fun toAttemptSourceType(value: String): com.azanahmed.cadreprep.core.model.AttemptSourceType =
        runCatching { com.azanahmed.cadreprep.core.model.AttemptSourceType.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.AttemptSourceType.PRACTICE)

    @TypeConverter
    fun fromDailyChallengeStatus(value: com.azanahmed.cadreprep.core.model.DailyChallengeStatus): String = value.name

    @TypeConverter
    fun toDailyChallengeStatus(value: String): com.azanahmed.cadreprep.core.model.DailyChallengeStatus =
        runCatching { com.azanahmed.cadreprep.core.model.DailyChallengeStatus.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.DailyChallengeStatus.NOT_STARTED)

    @TypeConverter
    fun fromMergeStatus(value: com.azanahmed.cadreprep.core.model.MergeStatus): String = value.name

    @TypeConverter
    fun toMergeStatus(value: String): com.azanahmed.cadreprep.core.model.MergeStatus =
        runCatching { com.azanahmed.cadreprep.core.model.MergeStatus.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.MergeStatus.NONE)

    @TypeConverter
    fun fromSyncEntityType(value: com.azanahmed.cadreprep.core.model.SyncEntityType): String = value.name

    @TypeConverter
    fun toSyncEntityType(value: String): com.azanahmed.cadreprep.core.model.SyncEntityType =
        runCatching { com.azanahmed.cadreprep.core.model.SyncEntityType.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.SyncEntityType.BOOKMARK)

    @TypeConverter
    fun fromSyncOperationType(value: com.azanahmed.cadreprep.core.model.SyncOperationType): String = value.name

    @TypeConverter
    fun toSyncOperationType(value: String): com.azanahmed.cadreprep.core.model.SyncOperationType =
        runCatching { com.azanahmed.cadreprep.core.model.SyncOperationType.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.SyncOperationType.UPSERT)

    @TypeConverter
    fun fromSyncOpStatus(value: com.azanahmed.cadreprep.core.model.SyncOpStatus): String = value.name

    @TypeConverter
    fun toSyncOpStatus(value: String): com.azanahmed.cadreprep.core.model.SyncOpStatus =
        runCatching { com.azanahmed.cadreprep.core.model.SyncOpStatus.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.SyncOpStatus.PENDING)

    @TypeConverter
    fun fromContentPackType(value: com.azanahmed.cadreprep.core.model.ContentPackType): String = value.name

    @TypeConverter
    fun toContentPackType(value: String): com.azanahmed.cadreprep.core.model.ContentPackType =
        runCatching { com.azanahmed.cadreprep.core.model.ContentPackType.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.ContentPackType.QUESTIONS)

    @TypeConverter
    fun fromContentPackInstallState(value: com.azanahmed.cadreprep.core.model.ContentPackInstallState): String = value.name

    @TypeConverter
    fun toContentPackInstallState(value: String): com.azanahmed.cadreprep.core.model.ContentPackInstallState =
        runCatching { com.azanahmed.cadreprep.core.model.ContentPackInstallState.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.ContentPackInstallState.AVAILABLE)

    @TypeConverter
    fun fromAiArtifactType(value: com.azanahmed.cadreprep.core.model.AiArtifactType): String = value.name

    @TypeConverter
    fun toAiArtifactType(value: String): com.azanahmed.cadreprep.core.model.AiArtifactType =
        runCatching { com.azanahmed.cadreprep.core.model.AiArtifactType.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.AiArtifactType.STUDY_MATERIAL)

    @TypeConverter
    fun fromEntitlementTier(value: com.azanahmed.cadreprep.core.model.EntitlementTier): String = value.name

    @TypeConverter
    fun toEntitlementTier(value: String): com.azanahmed.cadreprep.core.model.EntitlementTier =
        runCatching { com.azanahmed.cadreprep.core.model.EntitlementTier.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.EntitlementTier.FREE)

    @TypeConverter
    fun fromEntitlementStatus(value: com.azanahmed.cadreprep.core.model.EntitlementStatus): String = value.name

    @TypeConverter
    fun toEntitlementStatus(value: String): com.azanahmed.cadreprep.core.model.EntitlementStatus =
        runCatching { com.azanahmed.cadreprep.core.model.EntitlementStatus.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.EntitlementStatus.UNVERIFIED_PENDING_BACKEND)

    @TypeConverter
    fun fromVerificationSource(value: com.azanahmed.cadreprep.core.model.VerificationSource): String = value.name

    @TypeConverter
    fun toVerificationSource(value: String): com.azanahmed.cadreprep.core.model.VerificationSource =
        runCatching { com.azanahmed.cadreprep.core.model.VerificationSource.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.VerificationSource.UNVERIFIED_CLIENT_CLAIM)

    @TypeConverter
    fun fromAiOutputFeatureSurface(value: com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface): String = value.name

    @TypeConverter
    fun toAiOutputFeatureSurface(value: String): com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface =
        runCatching { com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface.QUESTION_TUTOR)

    @TypeConverter
    fun fromAiOutputReportReason(value: com.azanahmed.cadreprep.core.model.AiOutputReportReason): String = value.name

    @TypeConverter
    fun toAiOutputReportReason(value: String): com.azanahmed.cadreprep.core.model.AiOutputReportReason =
        runCatching { com.azanahmed.cadreprep.core.model.AiOutputReportReason.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.AiOutputReportReason.OTHER)

    @TypeConverter
    fun fromAiOutputReportStatus(value: com.azanahmed.cadreprep.core.model.AiOutputReportStatus): String = value.name

    @TypeConverter
    fun toAiOutputReportStatus(value: String): com.azanahmed.cadreprep.core.model.AiOutputReportStatus =
        runCatching { com.azanahmed.cadreprep.core.model.AiOutputReportStatus.valueOf(value) }
            .getOrDefault(com.azanahmed.cadreprep.core.model.AiOutputReportStatus.QUEUED_OFFLINE)
}
