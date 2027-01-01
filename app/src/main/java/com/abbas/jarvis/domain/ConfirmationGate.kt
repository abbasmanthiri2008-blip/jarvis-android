package com.abbas.jarvis.domain

import com.abbas.jarvis.data.ActionOrigin
import com.abbas.jarvis.data.ConfirmationStatus
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.data.SensitiveActionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * Enforces Section 7 of the Jarvis Master Prompt:
 * - One explicit on-screen Confirm button tap covers ONE action only.
 * - Voice alone or silence/maybe can NEVER approve a pending sensitive action.
 */
class ConfirmationGate {

    private val _pendingActions = MutableStateFlow<List<SensitiveAction>>(emptyList())
    val pendingActions: StateFlow<List<SensitiveAction>> = _pendingActions.asStateFlow()

    private val _history = MutableStateFlow<List<SensitiveAction>>(emptyList())
    val history: StateFlow<List<SensitiveAction>> = _history.asStateFlow()

    fun propose(action: SensitiveAction): SensitiveAction {
        val normalized = action.copy(status = ConfirmationStatus.PENDING)
        _pendingActions.update { listOf(normalized) + it }
        return normalized
    }

    fun proposeFromTool(
        actionTypeRaw: String?,
        title: String,
        what: String,
        recipient: String,
        amount: String,
        risk: String,
        origin: ActionOrigin,
        targetTaskId: String? = null
    ): SensitiveAction {
        val type = when (actionTypeRaw?.trim()?.uppercase(Locale.ENGLISH)) {
            "PAYMENT", "PURCHASE", "SUBSCRIPTION", "TRANSFER" -> SensitiveActionType.PAYMENT
            "BANK", "BANK_ACCOUNT" -> SensitiveActionType.BANK
            "PERSONAL", "PERSONAL_DATA", "CONTACTS", "PHOTOS", "HEALTH", "FAMILY" -> SensitiveActionType.PERSONAL_DATA
            "SEND", "SEND_MESSAGE", "EMAIL", "POST", "SEND_OR_POST" -> SensitiveActionType.SEND_OR_POST
            "DELETE", "MODIFY", "DELETE_OR_MODIFY", "DELETE_TASK", "DELETE_FILE" -> SensitiveActionType.DELETE_OR_MODIFY
            "INSTALL", "INSTALL_APP" -> SensitiveActionType.INSTALL_APP
            else -> SensitiveActionType.OTHER
        }
        return propose(
            SensitiveAction(
                type = type,
                title = title.ifBlank { type.label },
                what = what.ifBlank { "Action requested" },
                recipient = recipient.ifBlank { "Not specified" },
                amount = amount.ifBlank { "Not applicable" },
                risk = risk.ifBlank { "Please verify details carefully before confirming." },
                origin = origin,
                targetTaskId = targetTaskId
            )
        )
    }

    /**
     * Must ONLY be called from an explicit on-screen Confirm button tap.
     * Consumes the pending item immediately so one tap covers one action only.
     */
    fun confirmByUiTap(actionId: String): SensitiveAction? {
        var resolved: SensitiveAction? = null
        _pendingActions.update { current ->
            val match = current.firstOrNull { it.id == actionId && it.status == ConfirmationStatus.PENDING }
            if (match != null) {
                resolved = match.copy(status = ConfirmationStatus.CONFIRMED)
                current.filterNot { it.id == actionId }
            } else {
                current
            }
        }
        resolved?.let { done -> _history.update { listOf(done) + it.take(49) } }
        return resolved
    }

    fun cancel(actionId: String): SensitiveAction? {
        var resolved: SensitiveAction? = null
        _pendingActions.update { current ->
            val match = current.firstOrNull { it.id == actionId && it.status == ConfirmationStatus.PENDING }
            if (match != null) {
                resolved = match.copy(status = ConfirmationStatus.CANCELLED)
                current.filterNot { it.id == actionId }
            } else {
                current
            }
        }
        resolved?.let { done -> _history.update { listOf(done) + it.take(49) } }
        return resolved
    }

    fun hasPending(): Boolean = _pendingActions.value.isNotEmpty()
}
