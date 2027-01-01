package com.abbas.jarvis.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abbas.jarvis.JarvisApplication
import com.abbas.jarvis.ai.FirebaseStatus
import com.abbas.jarvis.ai.JarvisChatClient
import com.abbas.jarvis.ai.JarvisToolExecutor
import com.abbas.jarvis.ai.JarvisVoiceController
import com.abbas.jarvis.data.ActionOrigin
import com.abbas.jarvis.data.ChatMessage
import com.abbas.jarvis.data.JarvisFaceState
import com.abbas.jarvis.data.MemoryItem
import com.abbas.jarvis.data.MessageRole
import com.abbas.jarvis.data.MessageSource
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.data.SensitiveActionType
import com.abbas.jarvis.data.TaskCategory
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.data.TaskPriority
import com.abbas.jarvis.data.TranscriptEntry
import com.abbas.jarvis.data.VoiceConnectionState
import com.abbas.jarvis.domain.SecretGuard
import com.abbas.jarvis.reminder.TaskReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as JarvisApplication
    private val store = app.store
    val confirmationGate = app.confirmationGate

    val tasks: StateFlow<List<TaskItem>> = store.tasksFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val memories: StateFlow<List<MemoryItem>> = store.memoriesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val messages: StateFlow<List<ChatMessage>> = store.messagesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pendingActions: StateFlow<List<SensitiveAction>> = confirmationGate.pendingActions

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    val firebaseReady: Boolean
        get() = FirebaseStatus.isConfigured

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

    val voiceConnectionState: StateFlow<VoiceConnectionState> = voiceController.connectionState
    val voiceTranscript: StateFlow<List<TranscriptEntry>> = voiceController.transcript
    val voiceAudioLevel: StateFlow<Float> = voiceController.audioLevel
    val isJarvisSpeaking: StateFlow<Boolean> = voiceController.isJarvisSpeaking
    val voiceStatusMessage: StateFlow<String?> = voiceController.statusMessage

    val faceState: StateFlow<JarvisFaceState> = combine(
        pendingActions,
        _isSending,
        voiceConnectionState,
        isJarvisSpeaking
    ) { pending, sending, conn, speaking ->
        when {
            pending.isNotEmpty() -> JarvisFaceState.AWAITING_CONFIRM
            speaking -> JarvisFaceState.SPEAKING
            conn == VoiceConnectionState.RECONNECTING || conn == VoiceConnectionState.CONNECTING -> JarvisFaceState.RECONNECTING
            conn == VoiceConnectionState.CONNECTED -> JarvisFaceState.LISTENING
            conn == VoiceConnectionState.ERROR -> JarvisFaceState.ERROR
            sending -> JarvisFaceState.THINKING
            else -> JarvisFaceState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, JarvisFaceState.IDLE)

    fun sendTextMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank() || _isSending.value) return

        viewModelScope.launch {
            // Section 7 & 9: Warn if user pastes OTP/PIN/card/password into chat.
            val secretCheck = SecretGuard.checkForSecret(text)
            if (secretCheck.isBlocked) {
                appendMessage(
                    ChatMessage(
                        role = MessageRole.SYSTEM,
                        text = "Safety stop: ${secretCheck.reason}",
                        isWarning = true
                    )
                )
                return@launch
            }

            val historySnapshot = store.messagesFlow.first()
            appendMessage(
                ChatMessage(
                    role = MessageRole.USER,
                    text = text,
                    source = MessageSource.TEXT
                )
            )

            // Section 8: Scam / suspicious link warning immediately on device.
            if (SecretGuard.containsSuspiciousLink(text)) {
                appendMessage(
                    ChatMessage(
                        role = MessageRole.SYSTEM,
                        text = "Abbas, careful — this message contains a suspicious link pattern. Don't click it or enter any OTP/PIN/bank details.",
                        isWarning = true
                    )
                )
            }

            _isSending.value = true
            val result = chatClient.sendMessage(
                userText = text,
                history = historySnapshot,
                tasks = store.tasksFlow.first(),
                memories = store.memoriesFlow.first()
            )
            _isSending.value = false

            result.fold(
                onSuccess = { reply ->
                    appendMessage(
                        ChatMessage(
                            role = MessageRole.ASSISTANT,
                            text = reply,
                            source = MessageSource.TEXT
                        )
                    )
                },
                onFailure = { error ->
                    appendMessage(
                        ChatMessage(
                            role = MessageRole.SYSTEM,
                            text = error.message ?: "Unable to reach Gemini via Firebase AI Logic.",
                            isWarning = true
                        )
                    )
                }
            )
        }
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

    /**
     * Only invoked by explicit on-screen Confirm button tap.
     */
    fun confirmSensitiveAction(action: SensitiveAction) {
        val confirmed = confirmationGate.confirmByUiTap(action.id) ?: return
        viewModelScope.launch {
            if (confirmed.targetTaskId != null) {
                store.deleteTask(confirmed.targetTaskId)
                TaskReminderScheduler.cancel(app, confirmed.targetTaskId)
                appendMessage(
                    ChatMessage(
                        role = MessageRole.SYSTEM,
                        text = "Confirmed: deleted task '${confirmed.title.removePrefix("Delete task: ")}'."
                    )
                )
            } else {
                appendMessage(
                    ChatMessage(
                        role = MessageRole.SYSTEM,
                        text = "Abbas confirmed '${confirmed.title}'. In Version 1, external payment/bank/messaging apps aren't connected — please complete the final step manually in the official app (never share OTP/PIN)."
                    )
                )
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
        }
    }

    fun toggleLiveVoice() {
        when (voiceConnectionState.value) {
            VoiceConnectionState.CONNECTED,
            VoiceConnectionState.CONNECTING,
            VoiceConnectionState.RECONNECTING -> voiceController.stopSession()
            else -> voiceController.startSession()
        }
    }

    fun interruptJarvis() {
        voiceController.interruptJarvis()
    }

    fun manualReconnectVoice() {
        voiceController.manualReconnect()
    }

    private suspend fun appendMessage(message: ChatMessage) {
        val current = store.messagesFlow.first()
        store.saveMessages(current + message)
    }

    override fun onCleared() {
        voiceController.release()
        super.onCleared()
    }
}
