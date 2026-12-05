package com.azanahmed.cadreprep.core.di

import android.content.Context
import com.azanahmed.cadreprep.BuildConfig
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.common.SystemAppClock
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.repository.BookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionReportRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.database.repository.RoomBookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.RoomCatalogRepository
import com.azanahmed.cadreprep.core.database.repository.RoomPracticeRepository
import com.azanahmed.cadreprep.core.database.repository.RoomQuestionReportRepository
import com.azanahmed.cadreprep.core.database.repository.RoomQuestionRepository
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.datastore.DataStorePreferencesRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository

interface AppContainer {
    val dispatchers: AppDispatchers
    val clock: AppClock
    val isDebugContentAllowed: Boolean
    val database: CadrePrepDatabase
    val seedImporter: SeedImporter
    val preferencesRepository: PreferencesRepository
    val directoryRepository: DirectoryRepository
    val questionRepository: QuestionRepository
    val practiceRepository: PracticeRepository
    val bookmarkRepository: BookmarkRepository
    val questionReportRepository: QuestionReportRepository
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {
    override val dispatchers: AppDispatchers = AppDispatchers()

    override val clock: AppClock = SystemAppClock()

    override val isDebugContentAllowed: Boolean = BuildConfig.DEBUG

    override val database: CadrePrepDatabase = CadrePrepDatabase.create(context)

    override val seedImporter: SeedImporter = SeedImporter(
        context = context.applicationContext,
        database = database,
        dispatchers = dispatchers,
        clock = clock,
        isDebugContentAllowed = isDebugContentAllowed,
    )

    private val preferencesDataStore = DataStorePreferencesRepository.createDataStore(context)

    override val preferencesRepository: PreferencesRepository =
        DataStorePreferencesRepository(preferencesDataStore)

    override val directoryRepository: DirectoryRepository =
        RoomCatalogRepository(
            catalogDao = database.catalogDao(),
            seedImporter = seedImporter,
            dispatchers = dispatchers,
        )

    override val questionRepository: QuestionRepository =
        RoomQuestionRepository(
            questionDao = database.questionDao(),
            seedImporter = seedImporter,
            dispatchers = dispatchers,
            isDebugContentAllowed = isDebugContentAllowed,
        )

    override val practiceRepository: PracticeRepository =
        RoomPracticeRepository(
            practiceDao = database.practiceDao(),
            catalogDao = database.catalogDao(),
            questionRepository = questionRepository,
            interactionDao = database.interactionDao(),
            dispatchers = dispatchers,
            clock = clock,
        )

    override val bookmarkRepository: BookmarkRepository =
        RoomBookmarkRepository(
            interactionDao = database.interactionDao(),
            isDebugContentAllowed = isDebugContentAllowed,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val questionReportRepository: QuestionReportRepository =
        RoomQuestionReportRepository(
            interactionDao = database.interactionDao(),
            dispatchers = dispatchers,
            clock = clock,
        )
}
