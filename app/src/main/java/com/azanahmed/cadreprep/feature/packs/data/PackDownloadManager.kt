package com.azanahmed.cadreprep.feature.packs.data

import android.content.Context
import com.azanahmed.cadreprep.core.common.AppDispatchers
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

interface PackDownloader {
    suspend fun downloadPack(
        packId: String,
        version: Int,
        downloadUrl: String,
        expectedSha256: String,
        expectedSizeBytes: Long,
        onProgress: suspend (Int) -> Unit,
    ): Result<File>

    suspend fun readDecompressedPackJson(file: File): Result<String>

    fun deleteLocalPackFile(localFilePath: String?)
}

class OkHttpPackDownloader(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val dispatchers: AppDispatchers,
) : PackDownloader {

    private val packsDir: File
        get() = File(context.applicationContext.filesDir, "content_packs").apply { mkdirs() }

    override suspend fun downloadPack(
        packId: String,
        version: Int,
        downloadUrl: String,
        expectedSha256: String,
        expectedSizeBytes: Long,
        onProgress: suspend (Int) -> Unit,
    ): Result<File> = withContext(dispatchers.io) {
        if (!PACK_ID_REGEX.matches(packId)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid content pack identifier."))
        }
        if (version < 1) {
            return@withContext Result.failure(IllegalArgumentException("Content pack version must be >= 1."))
        }
        if (!downloadUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Only HTTPS content pack URLs are permitted."))
        }
        val normalizedSha = expectedSha256.trim().lowercase(Locale.ROOT)
        if (!SHA256_REGEX.matches(normalizedSha)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid content pack SHA-256 digest."))
        }
        if (expectedSizeBytes > MAX_COMPRESSED_BYTES) {
            return@withContext Result.failure(IllegalArgumentException("Content pack exceeds maximum allowed size (25 MB)."))
        }

        val tempFile = resolveConfinedPackFile("${packId}_v${version}.json.gz.tmp")
            ?: return@withContext Result.failure(SecurityException("Resolved temp pack path escapes packs directory."))
        val targetFile = resolveConfinedPackFile("${packId}_v${version}.json.gz")
            ?: return@withContext Result.failure(SecurityException("Resolved target pack path escapes packs directory."))
        if (tempFile.exists()) tempFile.delete()

        try {
            onProgress(0)
            val request = Request.Builder().url(downloadUrl).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download failed with HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty download response body.")
                val totalBytes = body.contentLength().takeIf { it > 0 } ?: expectedSizeBytes.takeIf { it > 0 } ?: -1L
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastReportedPercent = 0

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_COMPRESSED_BYTES) {
                                throw IOException("Downloaded pack exceeded 25 MB limit.")
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                if (pct >= lastReportedPercent + 5 || pct == 99) {
                                    lastReportedPercent = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha.equals(normalizedSha, ignoreCase = true)) {
                    tempFile.delete()
                    throw SecurityException(
                        "Pack checksum mismatch (expected $normalizedSha, got $actualSha).",
                    )
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(100)
                Result.success(targetFile)
            }
        } catch (ce: CancellationException) {
            tempFile.delete()
            throw ce
        } catch (e: Exception) {
            tempFile.delete()
            Result.failure(e)
        }
    }

    override suspend fun readDecompressedPackJson(file: File): Result<String> =
        withContext(dispatchers.io) {
            try {
                if (!file.exists()) {
                    return@withContext Result.failure(IOException("Downloaded pack file missing: ${file.name}"))
                }
                if (!isInsidePacksDir(file)) {
                    return@withContext Result.failure(SecurityException("Pack file is outside confined content packs directory."))
                }
                val out = ByteArrayOutputStream()
                GZIPInputStream(FileInputStream(file)).use { gzipIn ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = gzipIn.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_DECOMPRESSED_BYTES) {
                            throw IOException("Decompressed pack exceeded 50 MB safety limit.")
                        }
                        out.write(buffer, 0, read)
                    }
                }
                Result.success(out.toString(Charsets.UTF_8.name()))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override fun deleteLocalPackFile(localFilePath: String?) {
        if (localFilePath.isNullOrBlank()) return
        runCatching {
            val file = File(localFilePath)
            if (isInsidePacksDir(file) && file.exists()) {
                file.delete()
            }
        }
    }

    private fun resolveConfinedPackFile(fileName: String): File? {
        val baseCanonical = packsDir.canonicalFile
        val candidate = File(baseCanonical, fileName).canonicalFile
        val prefix = baseCanonical.path.let { if (it.endsWith(File.separator)) it else "$it${File.separator}" }
        return candidate.takeIf { it.path.startsWith(prefix) }
    }

    private fun isInsidePacksDir(file: File): Boolean {
        val basePath = packsDir.canonicalPath.let { if (it.endsWith(File.separator)) it else "$it${File.separator}" }
        return file.canonicalPath.startsWith(basePath)
    }

    companion object {
        val PACK_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,128}$")
        val SHA256_REGEX = Regex("^[0-9a-f]{64}$")
        const val MAX_COMPRESSED_BYTES = 25L * 1024L * 1024L
        const val MAX_DECOMPRESSED_BYTES = 50L * 1024L * 1024L
    }
}
