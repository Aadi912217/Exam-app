package com.azanahmed.cadreprep

import android.app.Application
import com.azanahmed.cadreprep.core.di.AppContainer
import com.azanahmed.cadreprep.core.di.DefaultAppContainer

class CadrePrepApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = DefaultAppContainer(applicationContext)
    }
}
