package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class ModelDownloader(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun modelsDir(): File {
        val dir = File(context.filesDir, "models")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listInstalledModels(): List<InstalledModel> {
        val dir = modelsDir()
        val files = dir.listFiles { f ->
            f.isFile && f.name.endsWith(".gguf", ignoreCase = true) && f.length() > 1_000_000L
        } ?: emptyArray()

        return files.sortedByDescending { it.lastModified() }.map { file ->
            val spec = ModelCatalog.lightweightModels.firstOrNull {
                it.fileName.equals(file.name, ignoreCase = true)
            }
            InstalledModel(
                fileName = file.name,
                displayName = spec?.name ?: file.name.removeSuffix(".gguf"),
                filePath = file.absolutePath,
                sizeBytes = file.length(),
                isBuiltInCatalog = spec != null,
                spec = spec
            )
        }
    }

    fun downloadModel(spec: GgufModelSpec): Flow<DownloadState> = flow {
        val targetFile = File(modelsDir(), spec.fileName)
        val partFile = File(modelsDir(), "${spec.fileName}.part")
        if (partFile.exists()) partFile.delete()

        val request = Request.Builder()
            .url(spec.downloadUrl)
            .header("User-Agent", "LlamaZ-Android/1.0")
            .build()

        emit(
            DownloadState.Downloading(
                modelId = spec.id,
                downloadedBytes = 0L,
                totalBytes = spec.approxSizeMb.toLong() * 1024L * 1024L,
                speedMbps = 0f
            )
        )

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                emit(DownloadState.Error(spec.id, "HTTP ${response.code}: Gagal mengunduh model"))
                return@flow
            }
            val body = response.body ?: run {
                emit(DownloadState.Error(spec.id, "Respons server kosong"))
                return@flow
            }
            val contentLength = body.contentLength().takeIf { it > 0L }
                ?: (spec.approxSizeMb.toLong() * 1024L * 1024L)

            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    var lastEmitTime = System.currentTimeMillis()
                    var lastBytes = 0L

                    while (coroutineContext.isActive) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        val deltaMs = now - lastEmitTime
                        if (deltaMs >= 250L) {
                            val deltaBytes = downloaded - lastBytes
                            val mbps = (deltaBytes.toFloat() / (1024f * 1024f)) / (deltaMs / 1000f)
                            emit(
                                DownloadState.Downloading(
                                    modelId = spec.id,
                                    downloadedBytes = downloaded,
                                    totalBytes = contentLength,
                                    speedMbps = mbps.coerceAtLeast(0f)
                                )
                            )
                            lastEmitTime = now
                            lastBytes = downloaded
                        }
                    }

                    if (!coroutineContext.isActive) {
                        partFile.delete()
                        return@flow
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                emit(DownloadState.Error(spec.id, "Gagal menyimpan file model ke penyimpanan internal"))
                return@flow
            }
            emit(DownloadState.Idle)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun importLocalGguf(uri: Uri): Result<InstalledModel> = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedName = resolveFileName(uri) ?: "custom_${System.currentTimeMillis()}.gguf"
            val cleanName = if (resolvedName.endsWith(".gguf", ignoreCase = true)) {
                resolvedName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            } else {
                "${resolvedName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.gguf"
            }

            val destFile = File(modelsDir(), cleanName)
            val partFile = File(modelsDir(), "$cleanName.part")
            if (partFile.exists()) partFile.delete()

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(partFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    output.flush()
                }
            } ?: error("Tidak dapat membaca file dari penyimpanan.")

            require(partFile.length() > 1_000_000L) {
                "File terlalu kecil atau bukan model GGUF yang valid."
            }

            if (destFile.exists()) destFile.delete()
            check(partFile.renameTo(destFile)) { "Gagal memindahkan model GGUF ke direktori lokal." }

            InstalledModel(
                fileName = destFile.name,
                displayName = destFile.name.removeSuffix(".gguf"),
                filePath = destFile.absolutePath,
                sizeBytes = destFile.length(),
                isBuiltInCatalog = false,
                spec = null
            )
        }
    }

    suspend fun deleteModel(filePath: String): Boolean = withContext(Dispatchers.IO) {
        val file = File(filePath)
        file.exists() && file.delete()
    }

    private fun resolveFileName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
