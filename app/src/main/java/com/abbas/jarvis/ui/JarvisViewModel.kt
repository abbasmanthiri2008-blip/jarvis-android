package com.abbas.jarvis.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abbas.jarvis.JarvisApplication
import com.abbas.jarvis.ai.FirebaseStatus
import com.abbas.jarvis.ai.JarvisChatClient
import com.abbas.jarvis.ai.JarvisToolExecutor
import com.abbas.jarvis.ai.JarvisVoiceController
import com.abbas.jarvis.data.ActionOrigin
import com.abbas.jarvis.data.AiEngineMode
import com.abbas.jarvis.data.ChatMessage
import com.abbas.jarvis.data.JarvisFaceState
import com.abbas.jarvis.data.LocalBackendMode
import com.abbas.jarvis.data.LocalModelSpec
import com.abbas.jarvis.data.MemoryItem
import com.abbas.jarvis.data.MessageRole
import com.abbas.jarvis.data.MessageSource
import com.abbas.jarvis.data.ModelDownloadState
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.data.SensitiveActionType
import com.abbas.jarvis.data.TaskCategory
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.data.TaskPriority
import com.abbas.jarvis.data.TranscriptEntry
import com.abbas.jarvis.data.VoiceConnectionState
import com.abbas.jarvis.data.VoiceInputLocale
import com.abbas.jarvis.domain.SecretGuard
import com.abbas.jarvis.local.LocalModelCatalog
import com.abbas.jarvis.local.OfflineVoiceController
import com.abbas.jarvis.reminder.TaskReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as JarvisApplication
    private val store = app.store
    private val modelManager = app.localModelManager
    private val localLlm = app.localLlmEngine
    val confirmationGate = app.confirmationGate

    val tasks: StateFlow<List<TaskItem>> = store.tasksFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val memories: StateFlow<List<MemoryItem>> = store.memoriesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val messages: StateFlow<List<ChatMessage>> = store.messagesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val aiEngineMode: StateFlow<AiEngineMode> = store.aiEngineModeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiEngineMode.AUTO)

    val localBackend: StateFlow<LocalBackendMode> = store.localBackendFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LocalBackendMode.CPU)

    val selectedModelId: StateFlow<String?> = store.selectedModelIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val customModels: StateFlow<List<LocalModelSpec>> = store.customModelsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allModels: StateFlow<List<LocalModelSpec>> = combine(customModels) { (custom) ->
        LocalModelCatalog.defaultModels + custom
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LocalModelCatalog.defaultModels)

    val voiceInputLocale: StateFlow<VoiceInputLocale> = store.voiceLocaleFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoiceInputLocale.AUTO_EN_IN)

    val downloadedModelIds: StateFlow<Set<String>> = modelManager.downloadedIds
    val modelDownloads: StateFlow<Map<String, ModelDownloadState>> = modelManager.downloads
    val modelImportStatus: StateFlow<String?> = modelManager.importStatus
    val loadedLocalModelName: StateFlow<String?> = localLlm.loadedModelName
    val isLoadingLocalModel: StateFlow<Boolean> = localLlm.isLoading
    val localModelError: StateFlow<String?> = localLlm.lastError

    val pendingActions: StateFlow<List<SensitiveAction>> = confirmationGate.pendingActions

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _avatarTranscript = MutableStateFlow<List<TranscriptEntry>>(emptyList())
    private var activeOfflinePartialId: String? = null

    val firebaseReady: Boolean
        get() = FirebaseStatus.isConfigured

    val freeStorageBytes: Long
        get() = modelManager.availableFreeBytes()

    private val toolExecutor = JarvisToolExecutor(
        store = store,
        confirmationGate = confirmationGate,
        onTaskChanged = { task ->
            if (task.completed || !task.reminderEnabled) {
                TaskReminderScheduler.cancel(app, task.id)
            } else {
                TaskReminderScheduler.schedule(app, task)
            }
        },
        onActionProposed = { _ -> }
    )

    private val chatClient = JarvisChatClient(toolExecutor)

    val voiceController = JarvisVoiceController(
        context = app,
        toolExecutor = toolExecutor,
        snapshotProvider = {
            store.tasksFlow.first() to store.memoriesFlow.first()
        },
        onCompletedTurnSynced = { isUser, text ->
            viewModelScope.launch {
                appendMessage(
                    ChatMessage(
                        role = if (isUser) MessageRole.USER else MessageRole.ASSISTANT,
                        text = text,
                        source = MessageSource.VOICE
                    )
                )
            }
        }
    )

    private val offlineVoiceController = OfflineVoiceController(
        context = app,
        onPartialUserSpeech = { partial ->
            upsertOfflinePartialUser(partial)
        },
        onFinalUserSpeech = { spokenText ->
            finalizeOfflineUserAndReply(spokenText)
        }
    )

    val voiceConnectionState: StateFlow<VoiceConnectionState> = voiceController.connectionState
    val cloudTranscript: StateFlow<List<TranscriptEntry>> = voiceController.transcript
    val cloudAudioLevel: StateFlow<Float> = voiceController.audioLevel
    val isCloudSpeaking: StateFlow<Boolean> = voiceController.isJarvisSpeaking
    val cloudStatusMessage: StateFlow<String?> = voiceController.statusMessage

    val isOfflineListening: StateFlow<Boolean> = offlineVoiceController.isListening
    val isOfflineSpeaking: StateFlow<Boolean> = offlineVoiceController.isSpeaking
    val offlineAudioLevel: StateFlow<Float> = offlineVoiceController.audioLevel
    val offlineStatusMessage: StateFlow<String?> = offlineVoiceController.statusMessage

    val useCloudVoiceNow: StateFlow<Boolean> = combine(aiEngineMode, loadedLocalModelName) { mode, loadedLocal ->
        when (mode) {
            AiEngineMode.CLOUD -> true
            AiEngineMode.LOCAL -> false
            AiEngineMode.AUTO -> firebaseReady && loadedLocal == null
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, firebaseReady)

    val voiceTranscript: StateFlow<List<TranscriptEntry>> = combine(
        useCloudVoiceNow,
        cloudTranscript,
        _avatarTranscript
    ) { isCloud, cloud, offline ->
        if (isCloud && cloud.isNotEmpty()) cloud else (offline + cloud).takeLast(80)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val isJarvisSpeaking: StateFlow<Boolean> = combine(
        isCloudSpeaking,
        isOfflineSpeaking
    ) { cloud, offline -> cloud || offline }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val avatarAudioLevel: StateFlow<Float> = combine(
        cloudAudioLevel,
        offlineAudioLevel
    ) { cloud, offline -> maxOf(cloud, offline) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0f)

    val avatarStatusMessage: StateFlow<String?> = combine(
        useCloudVoiceNow,
        cloudStatusMessage,
        offlineStatusMessage
    ) { isCloud, cloudMsg, offlineMsg ->
        if (isCloud) cloudMsg else offlineMsg
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val activeEngineLabel: StateFlow<String> = combine(
        aiEngineMode,
        loadedLocalModelName
    ) { mode, loaded ->
        when {
            mode == AiEngineMode.LOCAL && loaded != null -> "Local · $loaded"
            mode == AiEngineMode.LOCAL -> "Local · No model"
            mode == AiEngineMode.CLOUD && firebaseReady -> "Cloud · Gemini"
            mode == AiEngineMode.CLOUD -> "Cloud · Setup needed"
            firebaseReady -> "Auto · Gemini Cloud"
            loaded != null -> "Auto · $loaded"
            else -> "Offline · Load Model"
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, "Auto")

    val faceState: StateFlow<JarvisFaceState> = combine(
        pendingActions,
        _isSending,
        voiceConnectionState,
        isJarvisSpeaking,
        isOfflineListening
    ) { pending, sending, conn, speaking, offlineMic ->
        when {
            pending.isNotEmpty() -> JarvisFaceState.AWAITING_CONFIRM
            speaking -> JarvisFaceState.SPEAKING
            offlineMic -> JarvisFaceState.LISTENING
            conn == VoiceConnectionState.RECONNECTING || conn == VoiceConnectionState.CONNECTING -> JarvisFaceState.RECONNECTING
            conn == VoiceConnectionState.CONNECTED -> JarvisFaceState.LISTENING
            conn == VoiceConnectionState.ERROR -> JarvisFaceState.ERROR
            sending -> JarvisFaceState.THINKING
            else -> JarvisFaceState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, JarvisFaceState.IDLE)

    init {
        // Automatically load Abbas's previously selected downloaded local model on startup.
        viewModelScope.launch {
            modelManager.refreshDownloadedSet()
            val savedId = store.selectedModelIdFlow.first()
            val backend = store.localBackendFlow.first()
            val candidates = modelManager.allModels()
            val target = candidates.firstOrNull { it.id == savedId && modelManager.isModelDownloaded(it) }
                ?: candidates.firstOrNull { modelManager.isModelDownloaded(it) }
            if (target != null) {
                store.setSelectedModelId(target.id)
                localLlm.loadModel(target, modelManager.resolveModelFile(target), backend)
            }
        }
    }

    fun sendTextMessage(rawText: String, speakWithAvatar: Boolean = false) {
        val text = rawText.trim()
        if (text.isBlank() || _isSending.value) return

        viewModelScope.launch {
            val secretCheck = SecretGuard.checkForSecret(text)
            if (secretCheck.isBlocked) {
                val warn = "Safety stop: ${secretCheck.reason}"
                appendMessage(ChatMessage(role = MessageRole.SYSTEM, text = warn, isWarning = true))
                if (speakWithAvatar) {
                    appendAvatarEntry(isUser = false, text = warn, isFinal = true)
                    offlineVoiceController.speak(warn)
                }
                return@launch
            }

            val historySnapshot = store.messagesFlow.first()
            appendMessage(
                ChatMessage(
                    role = MessageRole.USER,
                    text = text,
                    source = if (speakWithAvatar) MessageSource.VOICE else MessageSource.TEXT
                )
            )
            if (speakWithAvatar && activeOfflinePartialId == null) {
                appendAvatarEntry(isUser = true, text = text, isFinal = true)
            }

            if (SecretGuard.containsSuspiciousLink(text)) {
                appendMessage(
                    ChatMessage(
                        role = MessageRole.SYSTEM,
                        text = "Abbas, careful — this message contains a suspicious link pattern. Don't click it or enter any OTP/PIN/bank details.",
                        isWarning = true
                    )
                )
            }

            val shouldUseLocal = shouldRunLocally()
            if (shouldUseLocal && SecretGuard.looksLikeSensitiveAction(text)) {
                confirmationGate.propose(
                    SensitiveAction(
                        type = SensitiveActionType.OTHER,
                        title = "Confirm sensitive request",
                        what = text,
                        recipient = "Check app / recipient before acting",
                        amount = "Check amount in official app",
                        risk = "Offline guard: Jarvis never pays, transfers, sends messages, or deletes without your Confirm tap.",
                        origin = if (speakWithAvatar) ActionOrigin.VOICE_TOOL else ActionOrigin.LOCAL_GUARD
                    )
                )
            }

            _isSending.value = true
            val result = if (shouldUseLocal) {
                ensureLocalModelLoaded()
                localLlm.generateReply(
                    userText = text,
                    tasks = store.tasksFlow.first(),
                    memories = store.memoriesFlow.first()
                )
            } else {
                chatClient.sendMessage(
                    userText = text,
                    history = historySnapshot,
                    tasks = store.tasksFlow.first(),
                    memories = store.memoriesFlow.first()
                )
            }
            _isSending.value = false

            result.fold(
                onSuccess = { reply ->
                    appendMessage(
                        ChatMessage(
                            role = MessageRole.ASSISTANT,
                            text = reply,
                            source = if (speakWithAvatar) MessageSource.VOICE else MessageSource.TEXT
                        )
                    )
                    if (speakWithAvatar) {
                        appendAvatarEntry(isUser = false, text = reply, isFinal = true)
                        offlineVoiceController.speak(reply)
                    }
                },
                onFailure = { error ->
                    val errText = error.message ?: "Unable to generate a reply right now."
                    appendMessage(
                        ChatMessage(
                            role = MessageRole.SYSTEM,
                            text = errText,
                            isWarning = true
                        )
                    )
                    if (speakWithAvatar) {
                        appendAvatarEntry(isUser = false, text = errText, isFinal = true)
                    }
                }
            )
        }
    }

    private suspend fun shouldRunLocally(): Boolean {
        return when (aiEngineMode.value) {
            AiEngineMode.LOCAL -> true
            AiEngineMode.CLOUD -> false
            AiEngineMode.AUTO -> {
                if (firebaseReady) false
                else true
            }
        }
    }

    private suspend fun ensureLocalModelLoaded() {
        if (localLlm.isLoaded()) return
        val savedId = store.selectedModelIdFlow.first()
        val backend = store.localBackendFlow.first()
        val models = modelManager.allModels()
        val spec = models.firstOrNull { it.id == savedId && modelManager.isModelDownloaded(it) }
            ?: models.firstOrNull { modelManager.isModelDownloaded(it) }
            ?: return
        localLlm.loadModel(spec, modelManager.resolveModelFile(spec), backend)
    }

    fun setAiEngineMode(mode: AiEngineMode) {
        viewModelScope.launch {
            store.setAiEngineMode(mode)
            if (mode == AiEngineMode.LOCAL) {
                voiceController.stopSession()
                ensureLocalModelLoaded()
            } else if (mode == AiEngineMode.CLOUD) {
                offlineVoiceController.stopListening()
                offlineVoiceController.stopSpeaking()
            }
        }
    }

    fun setLocalBackend(backend: LocalBackendMode) {
        viewModelScope.launch {
            store.setLocalBackend(backend)
            val currentId = store.selectedModelIdFlow.first() ?: return@launch
            val spec = modelManager.allModels().firstOrNull { it.id == currentId } ?: return@launch
            if (modelManager.isModelDownloaded(spec)) {
                localLlm.loadModel(spec, modelManager.resolveModelFile(spec), backend)
            }
        }
    }

    fun setVoiceInputLocale(locale: VoiceInputLocale) {
        viewModelScope.launch {
            store.setVoiceLocale(locale)
        }
    }

    fun downloadModel(spec: LocalModelSpec) {
        modelManager.startDownload(spec) { downloaded ->
            loadLocalModel(downloaded)
        }
    }

    fun cancelModelDownload(modelId: String) {
        modelManager.cancelDownload(modelId)
    }

    fun loadLocalModel(spec: LocalModelSpec) {
        viewModelScope.launch {
            store.setSelectedModelId(spec.id)
            val backend = store.localBackendFlow.first()
            localLlm.loadModel(spec, modelManager.resolveModelFile(spec), backend)
        }
    }

    fun importLocalModel(uri: Uri) {
        viewModelScope.launch {
            val result = modelManager.importModelFromUri(uri)
            result.onSuccess { spec ->
                loadLocalModel(spec)
                appendMessage(
                    ChatMessage(
                        role = MessageRole.SYSTEM,
                        text = "Imported local model '${spec.displayName}'. Loading it for offline Jarvis chat & avatar."
                    )
                )
            }.onFailure { err ->
                appendMessage(
                    ChatMessage(
                        role = MessageRole.SYSTEM,
                        text = "Could not import model: ${err.message}",
                        isWarning = true
                    )
                )
            }
        }
    }

    fun requestDeleteModel(spec: LocalModelSpec) {
        confirmationGate.propose(
            SensitiveAction(
                type = SensitiveActionType.DELETE_OR_MODIFY,
                title = "Delete local model: ${spec.displayName}",
                what = "Delete '${spec.fileName}' (${LocalModelCatalog.formatBytes(spec.sizeBytes)}) from device storage",
                recipient = "App-private storage",
                amount = "Not applicable",
                risk = "You will need to re-download or re-import this model to use it offline again.",
                origin = ActionOrigin.LOCAL_GUARD,
                targetModelId = spec.id
            )
        )
    }

    fun addTask(
        title: String,
        notes: String,
        dueAtMillis: Long?,
        priority: TaskPriority,
        category: TaskCategory,
        reminderEnabled: Boolean
    ) {
        viewModelScope.launch {
            val task = TaskItem(
                title = title,
                notes = notes,
                dueAtMillis = dueAtMillis,
                priority = priority,
                category = category,
                reminderEnabled = reminderEnabled && dueAtMillis != null
            )
            store.addTask(task)
            if (task.reminderEnabled) {
                TaskReminderScheduler.schedule(app, task)
            }
        }
    }

    fun toggleTaskComplete(task: TaskItem) {
        viewModelScope.launch {
            val updated = store.updateTask(task.id) { it.copy(completed = !it.completed) } ?: return@launch
            if (updated.completed) {
                TaskReminderScheduler.cancel(app, updated.id)
            } else if (updated.reminderEnabled) {
                TaskReminderScheduler.schedule(app, updated)
            }
        }
    }

    fun requestDeleteTask(task: TaskItem) {
        confirmationGate.propose(
            SensitiveAction(
                type = SensitiveActionType.DELETE_OR_MODIFY,
                title = "Delete task: ${task.title}",
                what = "Permanently remove '${task.title}' from your daily planner",
                recipient = "Jarvis Local Planner",
                amount = "Not applicable",
                risk = "This task and its scheduled reminder will be deleted.",
                origin = ActionOrigin.LOCAL_GUARD,
                targetTaskId = task.id
            )
        )
    }

    fun confirmSensitiveAction(action: SensitiveAction) {
        val confirmed = confirmationGate.confirmByUiTap(action.id) ?: return
        viewModelScope.launch {
            when {
                confirmed.targetTaskId != null -> {
                    store.deleteTask(confirmed.targetTaskId)
                    TaskReminderScheduler.cancel(app, confirmed.targetTaskId)
                    appendMessage(
                        ChatMessage(
                            role = MessageRole.SYSTEM,
                            text = "Confirmed: deleted task '${confirmed.title.removePrefix("Delete task: ")}'."
                        )
                    )
                }

                confirmed.targetModelId != null -> {
                    val spec = modelManager.allModels().firstOrNull { it.id == confirmed.targetModelId }
                    if (spec != null) {
                        if (selectedModelId.value == spec.id) {
                            localLlm.unload()
                        }
                        modelManager.deleteModel(spec)
                        appendMessage(
                            ChatMessage(
                                role = MessageRole.SYSTEM,
                                text = "Confirmed: deleted local model '${spec.displayName}'."
                            )
                        )
                    }
                }

                else -> {
                    appendMessage(
                        ChatMessage(
                            role = MessageRole.SYSTEM,
                            text = "Abbas confirmed '${confirmed.title}'. External payment/bank/messaging apps aren't connected — please complete the final step manually in the official app (never share OTP/PIN)."
                        )
                    )
                }
            }
            voiceController.notifyConfirmationDecision(confirmed, confirmed = true)
        }
    }

    fun cancelSensitiveAction(action: SensitiveAction) {
        val cancelled = confirmationGate.cancel(action.id) ?: return
        viewModelScope.launch {
            appendMessage(
                ChatMessage(
                    role = MessageRole.SYSTEM,
                    text = "Cancelled: '${cancelled.title}'. Nothing was changed."
                )
            )
            voiceController.notifyConfirmationDecision(cancelled, confirmed = false)
        }
    }

    fun addMemory(fact: String) {
        viewModelScope.launch {
            val result = store.addMemory(fact)
            result.onFailure { err ->
                appendMessage(
                    ChatMessage(
                        role = MessageRole.SYSTEM,
                        text = "Safety stop: ${err.message}",
                        isWarning = true
                    )
                )
            }
        }
    }

    fun forgetMemory(item: MemoryItem) {
        viewModelScope.launch {
            store.deleteMemoryById(item.id)
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            store.clearMessages()
            _avatarTranscript.value = emptyList()
            voiceController.clearTranscript()
        }
    }

    /**
     * Unified Avatar Mic button:
     * - Cloud mode (when Firebase is configured & selected) → Gemini Live API with Charon voice
     * - Local / Offline mode → Android SpeechRecognizer → Local LiteRT-LM model → Android TTS lip-sync
     */
    fun toggleAvatarVoice() {
        if (useCloudVoiceNow.value) {
            when (voiceConnectionState.value) {
                VoiceConnectionState.CONNECTED,
                VoiceConnectionState.CONNECTING,
                VoiceConnectionState.RECONNECTING -> voiceController.stopSession()
                else -> voiceController.startSession()
            }
        } else {
            if (isOfflineSpeaking.value) {
                offlineVoiceController.stopSpeaking()
            }
            if (isOfflineListening.value) {
                offlineVoiceController.stopListening()
            } else {
                offlineVoiceController.startListening(voiceInputLocale.value)
            }
        }
    }

    fun interruptJarvis() {
        voiceController.interruptJarvis()
        offlineVoiceController.stopSpeaking()
    }

    fun manualReconnectVoice() {
        voiceController.manualReconnect()
    }

    private fun upsertOfflinePartialUser(partial: String) {
        val currentId = activeOfflinePartialId
        if (currentId == null) {
            val entry = TranscriptEntry(isUser = true, text = partial, isFinal = false)
            activeOfflinePartialId = entry.id
            _avatarTranscript.update { (it + entry).takeLast(80) }
        } else {
            _avatarTranscript.update { list ->
                list.map { if (it.id == currentId) it.copy(text = partial) else it }
            }
        }
    }

    private fun finalizeOfflineUserAndReply(spokenText: String) {
        val currentId = activeOfflinePartialId
        if (currentId != null) {
            _avatarTranscript.update { list ->
                list.map { if (it.id == currentId) it.copy(text = spokenText, isFinal = true) else it }
            }
            activeOfflinePartialId = null
        } else {
            appendAvatarEntry(isUser = true, text = spokenText, isFinal = true)
        }
        sendTextMessage(spokenText, speakWithAvatar = true)
    }

    private fun appendAvatarEntry(isUser: Boolean, text: String, isFinal: Boolean) {
        _avatarTranscript.update {
            (it + TranscriptEntry(isUser = isUser, text = text, isFinal = isFinal)).takeLast(80)
        }
    }

    private suspend fun appendMessage(message: ChatMessage) {
        val current = store.messagesFlow.first()
        store.saveMessages(current + message)
    }

    override fun onCleared() {
        voiceController.release()
        offlineVoiceController.release()
        super.onCleared()
    }
}
