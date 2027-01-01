package com.abbas.jarvis.data

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class TaskPriority(val label: String, val sortOrder: Int) {
    HIGH("High", 0),
    MEDIUM("Medium", 1),
    LOW("Low", 2)
}

@Serializable
enum class TaskCategory(val label: String) {
    WORK("Work"),
    PERSONAL("Personal"),
    ERRAND("Errand"),
    HEALTH("Health"),
    LEARNING("Learning")
}

@Serializable
data class TaskItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String,
    val notes: String = "",
    val dueAtMillis: Long? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val category: TaskCategory = TaskCategory.PERSONAL,
    val completed: Boolean = false,
    val reminderEnabled: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM
}

@Serializable
enum class MessageSource {
    TEXT,
    VOICE
}

@Serializable
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: MessageRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val source: MessageSource = MessageSource.TEXT,
    val isWarning: Boolean = false,
    val linkedActionId: String? = null
)

@Serializable
enum class SensitiveActionType(val label: String) {
    PAYMENT("Payment / Transfer"),
    BANK("Bank Account"),
    PERSONAL_DATA("Personal Data"),
    SEND_OR_POST("Send / Post as Abbas"),
    DELETE_OR_MODIFY("Delete / Modify"),
    INSTALL_APP("Install App"),
    OTHER("Sensitive Action")
}

@Serializable
enum class ConfirmationStatus {
    PENDING,
    CONFIRMED,
    CANCELLED
}

@Serializable
enum class ActionOrigin {
    TEXT_TOOL,
    VOICE_TOOL,
    LOCAL_GUARD
}

@Serializable
data class SensitiveAction(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: SensitiveActionType = SensitiveActionType.OTHER,
    val title: String,
    val what: String,
    val recipient: String = "Not specified",
    val amount: String = "Not applicable",
    val risk: String,
    val status: ConfirmationStatus = ConfirmationStatus.PENDING,
    val origin: ActionOrigin = ActionOrigin.TEXT_TOOL,
    val targetTaskId: String? = null,
    val targetModelId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
enum class AiEngineMode(val label: String) {
    AUTO("Auto"),
    LOCAL("Local (Offline)"),
    CLOUD("Gemini Cloud")
}

@Serializable
enum class LocalBackendMode(val label: String) {
    CPU("CPU (Safe)"),
    GPU("GPU (Faster)")
}

@Serializable
enum class VoiceInputLocale(val label: String, val tag: String) {
    AUTO_EN_IN("English / Tanglish", "en-IN"),
    TAMIL("தமிழ் (Tamil)", "ta-IN")
}

@Serializable
data class LocalModelSpec(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val minRamGb: Int,
    val license: String,
    val summary: String,
    val downloadUrl: String,
    val isRecommended: Boolean = false,
    val isCustom: Boolean = false,
    val customPath: String? = null
)

data class ModelDownloadState(
    val modelId: String,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val isDownloading: Boolean = false,
    val errorMessage: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Serializable
data class MemoryItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val content: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class JarvisFaceState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    AWAITING_CONFIRM,
    RECONNECTING,
    ERROR
}

enum class VoiceConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR
}

data class TranscriptEntry(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isFinal: Boolean = false,
    val wasInterrupted: Boolean = false
)
