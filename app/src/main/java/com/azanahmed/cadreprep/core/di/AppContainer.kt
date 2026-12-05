package com.azanahmed.cadreprep.core.di

import android.content.Context
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.data.SeedDirectoryRepository
import com.azanahmed.cadreprep.core.datastore.DataStorePreferencesRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository

interface AppContainer {
    val dispatchers: AppDispatchers
    val preferencesRepository: PreferencesRepository
    val directoryRepository: DirectoryRepository
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {
    override val dispatchers: AppDispatchers = AppDispatchers()

    private val preferencesDataStore = DataStorePreferencesRepository.createDataStore(context)

    override val preferencesRepository: PreferencesRepository =
        DataStorePreferencesRepository(preferencesDataStore)

    override val directoryRepository: DirectoryRepository =
        SeedDirectoryRepository()
}
