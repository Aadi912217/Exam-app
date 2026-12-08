package com.azanahmed.cadreprep

import android.app.Application
import com.azanahmed.cadreprep.core.di.AppContainer
import com.azanahmed.cadreprep.core.di.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CadrePrepApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        appContainer = DefaultAppContainer(applicationContext)
        appContainer.syncOrchestrator.startObservingConnectivity()
        applicationScope.launch(appContainer.dispatchers.io) {
            appContainer.activeOwnerProvider.ensureInitialized()
            appContainer.seedImporter.ensureSeeded()
        }
    }
}
