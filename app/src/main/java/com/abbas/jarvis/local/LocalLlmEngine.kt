package com.abbas.jarvis.local

import android.content.Context
import com.abbas.jarvis.data.LocalBackendMode
import com.abbas.jarvis.data.LocalModelSpec
import com.abbas.jarvis.data.MemoryItem
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.domain.JarvisPrompt
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * On-device open-source LLM runtime powered by Google AI Edge LiteRT-LM.
 * Runs 100% offline with zero Firebase or cloud keys required.
 */
class LocalLlmEngine(
    private val context: Context
) {
    private val mutex = Mutex()
    private var engine: Engine? = null
    private var loadedModelPath: String? = null
    private var loadedBackend: LocalBackendMode? = null

    private val _loadedModelName = MutableStateFlow<String?>(null)
    val loadedModelName: StateFlow<String?> = _loadedModelName.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    suspend fun loadModel(
        spec: LocalModelSpec,
        modelFile: File,
        backendMode: LocalBackendMode
    ): Result<Unit> = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!modelFile.exists() || modelFile.length() < 1_000_000L) {
                return@withContext Result.failure(IllegalStateException("Model file not found. Download or import it first."))
            }
            if (loadedModelPath == modelFile.absolutePath && loadedBackend == backendMode && engine != null) {
                return@withContext Result.success(Unit)
            }

            closeInternal()
            _isLoading.value = true
            _lastError.value = null
            try {
                val backend = if (backendMode == LocalBackendMode.GPU) Backend.GPU() else Backend.CPU()
                val config = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = backend,
                    cacheDir = context.cacheDir.path
                )
                val newEngine = Engine(config)
                newEngine.initialize()
                engine = newEngine
                loadedModelPath = modelFile.absolutePath
                loadedBackend = backendMode
                _loadedModelName.value = spec.displayName
                Result.success(Unit)
            } catch (e: Exception) {
                // If GPU failed on an unsupported chipset, gracefully try CPU fallback once.
                if (backendMode == LocalBackendMode.GPU) {
                    try {
                        val fallback = Engine(
                            EngineConfig(
                                modelPath = modelFile.absolutePath,
                                backend = Backend.CPU(),
                                cacheDir = context.cacheDir.path
                            )
                        )
                        fallback.initialize()
                        engine = fallback
                        loadedModelPath = modelFile.absolutePath
                        loadedBackend = LocalBackendMode.CPU
                        _loadedModelName.value = "${spec.displayName} (CPU fallback)"
                        return@withContext Result.success(Unit)
                    } catch (fallbackErr: Exception) {
                        _lastError.value = fallbackErr.message ?: "Failed to load local model."
                        return@withContext Result.failure(fallbackErr)
                    }
                }
                _lastError.value = e.message ?: "Failed to load local model."
                Result.failure(e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    suspend fun generateReply(
        userText: String,
        tasks: List<TaskItem>,
        memories: List<MemoryItem>,
        onPartialText: ((String) -> Unit)? = null
    ): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val activeEngine = engine
                ?: return@withContext Result.failure(IllegalStateException("No local model loaded yet. Open Models to download or load one."))

            var conversation: Conversation? = null
            try {
                val systemPrompt = JarvisPrompt.buildLocalSystemInstruction(tasks = tasks, memories = memories)
                val convConfig = ConversationConfig(
                    systemInstruction = Contents.of(systemPrompt),
                    samplerConfig = SamplerConfig(topK = 24, topP = 0.9, temperature = 0.6)
                )
                conversation = activeEngine.createConversation(convConfig)

                val builder = StringBuilder()
                conversation.sendMessageAsync(userText).collect { chunk ->
                    val piece = chunk.toString()
                    if (piece.isNotEmpty()) {
                        builder.append(piece)
                        val cleaned = JarvisPrompt.stripThinkingTags(builder.toString())
                        if (cleaned.isNotEmpty()) {
                            onPartialText?.invoke(cleaned)
                        }
                    }
                }
                val finalReply = JarvisPrompt.stripThinkingTags(builder.toString())
                    .ifBlank { "I'm here, Abbas. Could you say that another way?" }
                Result.success(finalReply)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try {
                    conversation?.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    suspend fun unload() = mutex.withLock {
        withContext(Dispatchers.IO) {
            closeInternal()
        }
    }

    fun isLoaded(): Boolean = engine != null

    private fun closeInternal() {
        try {
            engine?.close()
        } catch (_: Exception) {
        }
        engine = null
        loadedModelPath = null
        loadedBackend = null
        _loadedModelName.value = null
    }
}
