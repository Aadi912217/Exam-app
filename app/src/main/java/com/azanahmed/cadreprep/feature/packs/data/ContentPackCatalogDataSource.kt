package com.azanahmed.cadreprep.feature.packs.data

import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.firebase.FirebaseEnvironment
import com.azanahmed.cadreprep.core.sync.RemoteSyncGateway
import com.azanahmed.cadreprep.feature.packs.domain.PackCatalogEntryDto
import com.azanahmed.cadreprep.feature.packs.domain.PackCatalogManifestDto
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

interface ContentPackCatalogDataSource {
    suspend fun fetchCatalogManifest(): Result<PackCatalogManifestDto>
}

class FirebaseHostingCatalogDataSource(
    private val okHttpClient: OkHttpClient,
    private val firebaseEnvironment: FirebaseEnvironment,
    private val remoteSyncGateway: RemoteSyncGateway,
    private val dispatchers: AppDispatchers,
    private val manifestUrlOverride: String? = null,
) : ContentPackCatalogDataSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetchCatalogManifest(): Result<PackCatalogManifestDto> =
        withContext(dispatchers.io) {
            val manifestUrl = resolveManifestUrl()
            if (manifestUrl != null) {
                try {
                    val request = Request.Builder()
                        .url(manifestUrl)
                        .get()
                        .build()
                    okHttpClient.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string().orEmpty()
                            if (body.isNotBlank()) {
                                val parsed = json.decodeFromString<PackCatalogManifestDto>(body)
                                val safePacks = parsed.packs.filter {
                                    it.isFree && it.downloadUrl.startsWith("https://")
                                }
                                return@withContext Result.success(parsed.copy(packs = safePacks))
                            }
                        } else if (response.code != 404) {
                            throw IOException("Catalog server returned HTTP ${response.code}")
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    // Fall back to Firestore public read-only catalog if available before returning error
                    val firestoreResult = fetchFromFirestoreFallback()
                    if (firestoreResult != null) return@withContext firestoreResult
                    return@withContext Result.failure(e)
                }
            }

            fetchFromFirestoreFallback()?.let { return@withContext it }

            Result.success(
                PackCatalogManifestDto(
                    schemaVersion = 1,
                    catalogVersion = 1,
                    generatedAtEpochMs = 0L,
                    packs = emptyList(),
                ),
            )
        }

    private suspend fun fetchFromFirestoreFallback(): Result<PackCatalogManifestDto>? {
        if (!remoteSyncGateway.isAvailable) return null
        val firestoreCatalog = remoteSyncGateway.fetchPublicContentPacks()
        if (firestoreCatalog.isFailure) return null
        val descriptors = firestoreCatalog.getOrDefault(emptyList())
            .filter { it.isFree && it.downloadUrl.startsWith("https://") }
            .map { d ->
                PackCatalogEntryDto(
                    packId = d.packId,
                    title = d.title,
                    description = d.description,
                    packType = d.packType.name,
                    isFree = d.isFree,
                    latestVersion = d.latestVersion,
                    downloadUrl = d.downloadUrl,
                    sha256 = d.sha256,
                    sizeBytes = d.sizeBytes,
                    questionCount = d.questionCount,
                    blueprintCount = d.blueprintCount,
                )
            }
        return Result.success(
            PackCatalogManifestDto(
                schemaVersion = 1,
                catalogVersion = 1,
                generatedAtEpochMs = 0L,
                packs = descriptors,
            ),
        )
    }

    private fun resolveManifestUrl(): String? {
        if (!manifestUrlOverride.isNullOrBlank()) {
            return manifestUrlOverride.takeIf { it.startsWith("https://") }
        }
        val projectId = firebaseEnvironment.firebaseApp?.options?.projectId?.takeIf { it.isNotBlank() }
            ?: return null
        return "https://$projectId.web.app/packs/catalog_manifest.json"
    }
}
