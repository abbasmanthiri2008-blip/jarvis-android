package com.abbas.jarvis.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.abbas.jarvis.domain.JarvisPrompt
import com.abbas.jarvis.domain.SecretGuard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_store")

class JarvisStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val TASKS = stringPreferencesKey("tasks_json")
        val MEMORIES = stringPreferencesKey("memories_json")
        val MESSAGES = stringPreferencesKey("messages_json")
        val AI_ENGINE_MODE = stringPreferencesKey("ai_engine_mode")
        val LOCAL_BACKEND = stringPreferencesKey("local_backend")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_local_model_id")
        val CUSTOM_MODELS = stringPreferencesKey("custom_local_models_json")
        val VOICE_LOCALE = stringPreferencesKey("voice_input_locale")
    }

    val tasksFlow: Flow<List<TaskItem>> = context.jarvisDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.TASKS], emptyList())
    }

    val memoriesFlow: Flow<List<MemoryItem>> = context.jarvisDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.MEMORIES], emptyList())
    }

    val messagesFlow: Flow<List<ChatMessage>> = context.jarvisDataStore.data.map { prefs ->
        val saved: List<ChatMessage> = decodeOrDefault(prefs[Keys.MESSAGES], emptyList())
        if (saved.isEmpty()) {
            listOf(
                ChatMessage(
                    role = MessageRole.ASSISTANT,
                    text = JarvisPrompt.INITIAL_GREETING,
                    source = MessageSource.TEXT
                )
            )
        } else {
            saved
        }
    }

    val aiEngineModeFlow: Flow<AiEngineMode> = context.jarvisDataStore.data.map { prefs ->
        val raw = prefs[Keys.AI_ENGINE_MODE]
        AiEngineMode.entries.firstOrNull { it.name == raw } ?: AiEngineMode.AUTO
    }

    val localBackendFlow: Flow<LocalBackendMode> = context.jarvisDataStore.data.map { prefs ->
        val raw = prefs[Keys.LOCAL_BACKEND]
        LocalBackendMode.entries.firstOrNull { it.name == raw } ?: LocalBackendMode.CPU
    }

    val selectedModelIdFlow: Flow<String?> = context.jarvisDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_MODEL_ID]
    }

    val customModelsFlow: Flow<List<LocalModelSpec>> = context.jarvisDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.CUSTOM_MODELS], emptyList())
    }

    val voiceLocaleFlow: Flow<VoiceInputLocale> = context.jarvisDataStore.data.map { prefs ->
        val raw = prefs[Keys.VOICE_LOCALE]
        VoiceInputLocale.entries.firstOrNull { it.name == raw } ?: VoiceInputLocale.AUTO_EN_IN
    }

    suspend fun setAiEngineMode(mode: AiEngineMode) {
        context.jarvisDataStore.edit { it[Keys.AI_ENGINE_MODE] = mode.name }
    }

    suspend fun setLocalBackend(backend: LocalBackendMode) {
        context.jarvisDataStore.edit { it[Keys.LOCAL_BACKEND] = backend.name }
    }

    suspend fun setSelectedModelId(modelId: String?) {
        context.jarvisDataStore.edit { prefs ->
            if (modelId == null) prefs.remove(Keys.SELECTED_MODEL_ID)
            else prefs[Keys.SELECTED_MODEL_ID] = modelId
        }
    }

    suspend fun saveCustomModels(models: List<LocalModelSpec>) {
        context.jarvisDataStore.edit { it[Keys.CUSTOM_MODELS] = json.encodeToString(models) }
    }

    suspend fun setVoiceLocale(locale: VoiceInputLocale) {
        context.jarvisDataStore.edit { it[Keys.VOICE_LOCALE] = locale.name }
    }

    suspend fun getTasks(): List<TaskItem> = tasksFlow.first()

    suspend fun saveTasks(tasks: List<TaskItem>) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.TASKS] = json.encodeToString(tasks)
        }
    }

    suspend fun addTask(task: TaskItem): List<TaskItem> {
        var updated: List<TaskItem> = emptyList()
        context.jarvisDataStore.edit { prefs ->
            val current: List<TaskItem> = decodeOrDefault(prefs[Keys.TASKS], emptyList())
            updated = listOf(task) + current
            prefs[Keys.TASKS] = json.encodeToString(updated)
        }
        return updated
    }

    suspend fun updateTask(taskId: String, transform: (TaskItem) -> TaskItem): TaskItem? {
        var result: TaskItem? = null
        context.jarvisDataStore.edit { prefs ->
            val current: List<TaskItem> = decodeOrDefault(prefs[Keys.TASKS], emptyList())
            val updated = current.map { item ->
                if (item.id == taskId) {
                    transform(item).also { result = it }
                } else {
                    item
                }
            }
            prefs[Keys.TASKS] = json.encodeToString(updated)
        }
        return result
    }

    suspend fun deleteTask(taskId: String): Boolean {
        var removed = false
        context.jarvisDataStore.edit { prefs ->
            val current: List<TaskItem> = decodeOrDefault(prefs[Keys.TASKS], emptyList())
            val updated = current.filterNot { item ->
                (item.id == taskId).also { if (it) removed = true }
            }
            prefs[Keys.TASKS] = json.encodeToString(updated)
        }
        return removed
    }

    /**
     * Enforces SecretGuard before persisting any memory note.
     * Returns null if blocked (secret detected).
     */
    suspend fun addMemory(fact: String): Result<MemoryItem> {
        val guard = SecretGuard.checkForSecret(fact)
        if (guard.isBlocked) {
            return Result.failure(IllegalArgumentException(guard.reason ?: "Secret blocked"))
        }
        val item = MemoryItem(content = fact.trim())
        context.jarvisDataStore.edit { prefs ->
            val current: List<MemoryItem> = decodeOrDefault(prefs[Keys.MEMORIES], emptyList())
            prefs[Keys.MEMORIES] = json.encodeToString(listOf(item) + current)
        }
        return Result.success(item)
    }

    suspend fun deleteMemoryById(memoryId: String) {
        context.jarvisDataStore.edit { prefs ->
            val current: List<MemoryItem> = decodeOrDefault(prefs[Keys.MEMORIES], emptyList())
            prefs[Keys.MEMORIES] = json.encodeToString(current.filterNot { it.id == memoryId })
        }
    }

    suspend fun forgetMatchingMemory(query: String): Int {
        var removedCount = 0
        val q = query.trim().lowercase()
        if (q.isEmpty()) return 0
        context.jarvisDataStore.edit { prefs ->
            val current: List<MemoryItem> = decodeOrDefault(prefs[Keys.MEMORIES], emptyList())
            val kept = current.filterNot { item ->
                item.content.lowercase().contains(q).also { if (it) removedCount++ }
            }
            prefs[Keys.MEMORIES] = json.encodeToString(kept)
        }
        return removedCount
    }

    suspend fun saveMessages(messages: List<ChatMessage>) {
        context.jarvisDataStore.edit { prefs ->
            // Keep latest 150 messages so DataStore stays fast and light.
            prefs[Keys.MESSAGES] = json.encodeToString(messages.takeLast(150))
        }
    }

    suspend fun clearMessages() {
        context.jarvisDataStore.edit { prefs ->
            prefs.remove(Keys.MESSAGES)
        }
    }

    private inline fun <reified T> decodeOrDefault(raw: String?, defaultValue: T): T {
        if (raw.isNullOrBlank()) return defaultValue
        return try {
            json.decodeFromString<T>(raw)
        } catch (_: Exception) {
            defaultValue
        }
    }
}
