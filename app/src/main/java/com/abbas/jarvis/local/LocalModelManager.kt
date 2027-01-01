package com.abbas.jarvis.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.abbas.jarvis.data.JarvisStore
import com.abbas.jarvis.data.LocalModelSpec
import com.abbas.jarvis.data.ModelDownloadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Manages downloading, importing, listing, and deleting on-device open-source LiteRT-LM model files.
 */
class LocalModelManager(
    private val context: Context,
    private val store: JarvisStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val modelsDir: File = File(context.filesDir, "local_models").apply { mkdirs() }

    private val _downloads = MutableStateFlow<Map<String, ModelDownloadState>>(emptyMap())
    val downloads: StateFlow<Map<String, ModelDownloadState>> = _downloads.asStateFlow()

    private val _downloadedIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadedIds: StateFlow<Set<String>> = _downloadedIds.asStateFlow()

    private val _importStatus = MutableStateFlow<String?>(null)
    val importStatus: StateFlow<String?> = _importStatus.asStateFlow()

    private val activeJobs = mutableMapOf<String, Job>()

    init {
        scope.launch { refreshDownloadedSet() }
    }

    fun availableFreeBytes(): Long = modelsDir.usableSpace

    fun resolveModelFile(spec: LocalModelSpec): File {
        if (spec.isCustom && !spec.customPath.isNullOrBlank()) {
            return File(spec.customPath)
        }
        return File(modelsDir, spec.fileName)
    }

    fun isModelDownloaded(spec: LocalModelSpec): Boolean {
        val file = resolveModelFile(spec)
        return file.exists() && file.length() > 1_000_000L
    }

    suspend fun allModels(): List<LocalModelSpec> {
        val custom = store.customModelsFlow.first()
        return LocalModelCatalog.defaultModels + custom
    }

    suspend fun refreshDownloadedSet() {
        val models = allModels()
        val ids = models.filter { isModelDownloaded(it) }.map { it.id }.toSet()
        _downloadedIds.value = ids
    }

    fun startDownload(spec: LocalModelSpec, onCompleted: (LocalModelSpec) -> Unit = {}) {
        if (activeJobs[spec.id]?.isActive == true) return
        if (spec.downloadUrl.isBlank()) return

        val partFile = File(modelsDir, "${spec.fileName}.part")
        val targetFile = resolveModelFile(spec)

        // Check free disk space (+120 MB safety buffer)
        if (modelsDir.usableSpace < spec.sizeBytes + 120_000_000L) {
            _downloads.update {
                it + (spec.id to ModelDownloadState(
                    modelId = spec.id,
                    totalBytes = spec.sizeBytes,
                    errorMessage = "Not enough free storage. Need ~${LocalModelCatalog.formatBytes(spec.sizeBytes + 120_000_000L)}."
                ))
            }
            return
        }

        activeJobs[spec.id] = scope.launch {
            _downloads.update {
                it + (spec.id to ModelDownloadState(
                    modelId = spec.id,
                    bytesDownloaded = 0L,
                    totalBytes = spec.sizeBytes,
                    isDownloading = true
                ))
            }
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(spec.downloadUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "JarvisAndroid/1.1")
                }

                // Follow cross-host redirects explicitly (Hugging Face CDN redirects to Xet/S3).
                var redirects = 0
                while (connection!!.responseCode in 300..399 && redirects < 6) {
                    val nextUrl = connection.getHeaderField("Location") ?: break
                    connection.disconnect()
                    connection = (URL(nextUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = true
                        connectTimeout = 20_000
                        readTimeout = 30_000
                        setRequestProperty("User-Agent", "JarvisAndroid/1.1")
                    }
                    redirects++
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Server returned HTTP $code")
                }

                val total = connection.contentLengthLong.takeIf { it > 0L } ?: spec.sizeBytes
                var downloaded = 0L
                var lastUiUpdate = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdate >= 180L || downloaded >= total) {
                                lastUiUpdate = now
                                _downloads.update {
                                    it + (spec.id to ModelDownloadState(
                                        modelId = spec.id,
                                        bytesDownloaded = downloaded,
                                        totalBytes = total,
                                        isDownloading = true
                                    ))
                                }
                            }
                        }
                        output.fd.sync()
                    }
                }

                if (!isActive) {
                    partFile.delete()
                    return@launch
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                _downloads.update { it - spec.id }
                refreshDownloadedSet()
                withContext(Dispatchers.Main) { onCompleted(spec) }
            } catch (ce: CancellationException) {
                partFile.delete()
                _downloads.update { it - spec.id }
                throw ce
            } catch (e: Exception) {
                partFile.delete()
                _downloads.update {
                    it + (spec.id to ModelDownloadState(
                        modelId = spec.id,
                        totalBytes = spec.sizeBytes,
                        isDownloading = false,
                        errorMessage = e.message ?: "Download failed."
                    ))
                }
            } finally {
                connection?.disconnect()
                activeJobs.remove(spec.id)
            }
        }
    }

    fun cancelDownload(modelId: String) {
        activeJobs[modelId]?.cancel()
        activeJobs.remove(modelId)
        _downloads.update { it - modelId }
    }

    suspend fun importModelFromUri(uri: Uri): Result<LocalModelSpec> = withContext(Dispatchers.IO) {
        try {
            _importStatus.value = "Copying model file into Jarvis…"
            val displayName = queryDisplayName(uri) ?: "custom-${UUID.randomUUID().toString().take(6)}.litertlm"
            val sanitized = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val fileName = if (sanitized.endsWith(".litertlm", ignoreCase = true) || sanitized.endsWith(".task", ignoreCase = true)) {
                sanitized
            } else {
                "$sanitized.litertlm"
            }
            val dest = File(modelsDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    output.fd.sync()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Could not read selected file."))

            if (dest.length() < 1_000_000L) {
                dest.delete()
                return@withContext Result.failure(IllegalArgumentException("Selected file is too small to be a LiteRT-LM model."))
            }

            val spec = LocalModelSpec(
                id = "custom-${UUID.randomUUID().toString().take(6)}",
                displayName = displayName.removeSuffix(".litertlm").removeSuffix(".task"),
                fileName = fileName,
                sizeBytes = dest.length(),
                minRamGb = 6,
                license = "User Imported",
                summary = "Imported from device storage ($fileName).",
                downloadUrl = "",
                isCustom = true,
                customPath = dest.absolutePath
            )
            val existing = store.customModelsFlow.first()
            store.saveCustomModels(listOf(spec) + existing)
            refreshDownloadedSet()
            _importStatus.value = null
            Result.success(spec)
        } catch (e: Exception) {
            _importStatus.value = null
            Result.failure(e)
        }
    }

    suspend fun deleteModel(spec: LocalModelSpec): Boolean = withContext(Dispatchers.IO) {
        cancelDownload(spec.id)
        val file = resolveModelFile(spec)
        val deleted = if (file.exists()) file.delete() else true
        File(modelsDir, "${spec.fileName}.part").delete()
        if (spec.isCustom) {
            val remaining = store.customModelsFlow.first().filterNot { it.id == spec.id }
            store.saveCustomModels(remaining)
        }
        val selected = store.selectedModelIdFlow.first()
        if (selected == spec.id) {
            store.setSelectedModelId(null)
        }
        refreshDownloadedSet()
        deleted
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }
}
