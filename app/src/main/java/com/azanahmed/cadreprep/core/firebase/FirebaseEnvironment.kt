package com.azanahmed.cadreprep.core.firebase

import android.content.Context
import android.util.Log
import com.azanahmed.cadreprep.BuildConfig
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.model.FirebaseAvailability
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

class FirebaseEnvironment(
    context: Context,
) {
    private val appContext: Context = context.applicationContext

    val databaseId: String? = runCatching {
        appContext.getString(R.string.firestore_database_id).takeIf { it.isNotBlank() }
    }.getOrNull()

    val defaultWebClientId: String? = runCatching {
        appContext.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
    }.getOrNull()

    private var cachedApp: FirebaseApp? = null
    private var appCheckConfigured: Boolean = false

    val firebaseApp: FirebaseApp?
        get() = cachedApp ?: resolveFirebaseApp()

    val availability: FirebaseAvailability
        get() {
            val app = firebaseApp ?: return FirebaseAvailability.UNCONFIGURED
            if (databaseId.isNullOrBlank() || defaultWebClientId.isNullOrBlank()) {
                return FirebaseAvailability.UNCONFIGURED
            }
            val playServicesStatus = runCatching {
                GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext)
            }.getOrNull()
            return if (playServicesStatus != null && playServicesStatus != ConnectionResult.SUCCESS) {
                if (BuildConfig.DEBUG) {
                    // Emulators/tests may report Play Services needing update without blocking local Firestore config
                    FirebaseAvailability.AVAILABLE
                } else {
                    FirebaseAvailability.PLAY_SERVICES_UNAVAILABLE
                }
            } else {
                FirebaseAvailability.AVAILABLE
            }.also {
                app.name // keeps app reference used
            }
        }

    val firebaseAuth: FirebaseAuth?
        get() {
            val app = firebaseApp ?: return null
            return runCatching { FirebaseAuth.getInstance(app) }
                .onFailure { Log.w(TAG, "FirebaseAuth unavailable in current runtime", it) }
                .getOrNull()
        }

    val firestore: FirebaseFirestore?
        get() {
            val app = firebaseApp ?: return null
            val dbId = databaseId ?: return null
            return runCatching {
                configureAppCheck(app)
                val db = FirebaseFirestore.getInstance(app, dbId)
                runCatching {
                    val settings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                        .build()
                    db.firestoreSettings = settings
                }
                db
            }.onFailure {
                Log.w(TAG, "FirebaseFirestore($dbId) unavailable in current runtime", it)
            }.getOrNull()
        }

    private fun resolveFirebaseApp(): FirebaseApp? {
        val existing = runCatching { FirebaseApp.getApps(appContext).firstOrNull() }.getOrNull()
        if (existing != null) {
            cachedApp = existing
            return existing
        }
        val initialized = runCatching { FirebaseApp.initializeApp(appContext) }
            .onFailure { Log.w(TAG, "FirebaseApp not initialized (test or unconfigured build)", it) }
            .getOrNull()
        cachedApp = initialized
        return initialized
    }

    private fun configureAppCheck(app: FirebaseApp) {
        if (appCheckConfigured) return
        runCatching {
            val appCheck = FirebaseAppCheck.getInstance(app)
            val factory = if (BuildConfig.DEBUG) {
                DebugAppCheckProviderFactory.getInstance()
            } else {
                PlayIntegrityAppCheckProviderFactory.getInstance()
            }
            appCheck.installAppCheckProviderFactory(factory)
            appCheckConfigured = true
        }.onFailure {
            Log.w(TAG, "Firebase App Check initialization skipped", it)
        }
    }

    companion object {
        private const val TAG = "FirebaseEnv"
    }
}
