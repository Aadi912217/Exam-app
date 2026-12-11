package com.azanahmed.cadreprep.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.azanahmed.cadreprep.core.database.converter.DatabaseConverters
import com.azanahmed.cadreprep.core.database.dao.AccountDao
import com.azanahmed.cadreprep.core.database.dao.AiArtifactDao
import com.azanahmed.cadreprep.core.database.dao.AnalyticsDao
import com.azanahmed.cadreprep.core.database.dao.CatalogDao
import com.azanahmed.cadreprep.core.database.dao.ContentPackDao
import com.azanahmed.cadreprep.core.database.dao.DailyChallengeDao
import com.azanahmed.cadreprep.core.database.dao.EntitlementDao
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.dao.MockExamDao
import com.azanahmed.cadreprep.core.database.dao.OwnerDataDao
import com.azanahmed.cadreprep.core.database.dao.PracticeDao
import com.azanahmed.cadreprep.core.database.dao.ProgressDao
import com.azanahmed.cadreprep.core.database.dao.QuestionDao
import com.azanahmed.cadreprep.core.database.dao.RevisionDao
import com.azanahmed.cadreprep.core.database.dao.SeedMetadataDao
import com.azanahmed.cadreprep.core.database.dao.SyncDao
import com.azanahmed.cadreprep.core.database.entity.AccountPreferenceEntity
import com.azanahmed.cadreprep.core.database.entity.AiOutputReportEntity
import com.azanahmed.cadreprep.core.database.entity.AiSavedArtifactEntity
import com.azanahmed.cadreprep.core.database.entity.AuthoritySourceEntity
import com.azanahmed.cadreprep.core.database.entity.BookmarkEntity
import com.azanahmed.cadreprep.core.database.entity.ContentPackEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.EntitlementCacheEntity
import com.azanahmed.cadreprep.core.database.entity.ExamConfigurationEntity
import com.azanahmed.cadreprep.core.database.entity.ExamEntity
import com.azanahmed.cadreprep.core.database.entity.ExamFocusAreaEntity
import com.azanahmed.cadreprep.core.database.entity.ExaminationAuthorityEntity
import com.azanahmed.cadreprep.core.database.entity.InstalledContentMetadataEntity
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptSectionEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintSourceEntity
import com.azanahmed.cadreprep.core.database.entity.MockExamAttemptEntity
import com.azanahmed.cadreprep.core.database.entity.MockSectionEntity
import com.azanahmed.cadreprep.core.database.entity.PendingSyncOpEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionSubjectFilterEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionExamLinkEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionReportEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionSnapshotEntity
import com.azanahmed.cadreprep.core.database.entity.SeedMetadataEntity
import com.azanahmed.cadreprep.core.database.entity.SubjectEntity
import com.azanahmed.cadreprep.core.database.entity.SyllabusEntity
import com.azanahmed.cadreprep.core.database.entity.SyllabusEntryEntity
import com.azanahmed.cadreprep.core.database.entity.SyncStateEntity
import com.azanahmed.cadreprep.core.database.entity.TopicEntity
import com.azanahmed.cadreprep.core.database.entity.UserProgressEntity
import com.azanahmed.cadreprep.core.database.migration.DatabaseMigrations

@Database(
    entities = [
        ExaminationAuthorityEntity::class,
        AuthoritySourceEntity::class,
        ExamEntity::class,
        ExamFocusAreaEntity::class,
        SubjectEntity::class,
        TopicEntity::class,
        ExamConfigurationEntity::class,
        SyllabusEntity::class,
        SyllabusEntryEntity::class,
        QuestionEntity::class,
        QuestionOptionEntity::class,
        QuestionExamLinkEntity::class,
        PracticeSessionEntity::class,
        PracticeSessionSubjectFilterEntity::class,
        PracticeSessionQuestionEntity::class,
        PracticeAnswerEntity::class,
        BookmarkEntity::class,
        QuestionReportEntity::class,
        SeedMetadataEntity::class,
        InstalledContentMetadataEntity::class,
        MockBlueprintEntity::class,
        MockBlueprintSourceEntity::class,
        MockSectionEntity::class,
        MockExamAttemptEntity::class,
        MockAttemptSectionEntity::class,
        MockAttemptQuestionEntity::class,
        MockAttemptAnswerEntity::class,
        QuestionAttemptEventEntity::class,
        UserProgressEntity::class,
        DailyChallengeEntity::class,
        DailyChallengeQuestionEntity::class,
        LocalAccountProfileEntity::class,
        AccountPreferenceEntity::class,
        PendingSyncOpEntity::class,
        SyncStateEntity::class,
        ContentPackEntity::class,
        QuestionSnapshotEntity::class,
        AiSavedArtifactEntity::class,
        AiOutputReportEntity::class,
        EntitlementCacheEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class CadrePrepDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun questionDao(): QuestionDao
    abstract fun practiceDao(): PracticeDao
    abstract fun interactionDao(): InteractionDao
    abstract fun seedMetadataDao(): SeedMetadataDao
    abstract fun mockExamDao(): MockExamDao
    abstract fun progressDao(): ProgressDao
    abstract fun revisionDao(): RevisionDao
    abstract fun analyticsDao(): AnalyticsDao
    abstract fun dailyChallengeDao(): DailyChallengeDao
    abstract fun accountDao(): AccountDao
    abstract fun syncDao(): SyncDao
    abstract fun contentPackDao(): ContentPackDao
    abstract fun ownerDataDao(): OwnerDataDao
    abstract fun aiArtifactDao(): AiArtifactDao
    abstract fun entitlementDao(): EntitlementDao

    companion object {
        const val DATABASE_NAME = "cadreprep.db"

        fun create(context: Context): CadrePrepDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CadrePrepDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .build()
    }
}
