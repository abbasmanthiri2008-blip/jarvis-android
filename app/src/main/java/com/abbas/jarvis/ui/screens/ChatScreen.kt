package com.abbas.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.ChatMessage
import com.abbas.jarvis.data.JarvisFaceState
import com.abbas.jarvis.data.MessageRole
import com.abbas.jarvis.data.MessageSource
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.ui.components.ConfirmationCard
import com.abbas.jarvis.ui.components.JarvisFace
import com.abbas.jarvis.ui.theme.JarvisColors

private val quickRoutinePrompts = listOf(
    "Good morning Jarvis",
    "Plan my day",
    "இன்னைக்கு என்ன வேலை?",
    "Good night Jarvis"
)

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    pendingActions: List<SensitiveAction>,
    faceState: JarvisFaceState,
    isSending: Boolean,
    firebaseReady: Boolean,
    activeEngineLabel: String,
    hasLocalModelLoaded: Boolean,
    onSendMessage: (String) -> Unit,
    onOpenVoice: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenSettings: () -> Unit,
    onConfirmAction: (SensitiveAction) -> Unit,
    onCancelAction: (SensitiveAction) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, pendingActions.size) {
        val total = messages.size + pendingActions.size
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header with animated mini face
        Surface(
            color = JarvisColors.Surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JarvisFace(state = faceState, size = 46.dp, onTap = onOpenVoice)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jarvis",
                        style = MaterialTheme.typography.titleMedium,
                        color = JarvisColors.TextPrimary
                    )
                    Text(
                        text = when {
                            isSending -> "Thinking..."
                            pendingActions.isNotEmpty() -> "Waiting for your Confirm tap"
                            else -> activeEngineLabel
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (pendingActions.isNotEmpty()) JarvisColors.Amber else JarvisColors.TextSecondary
                    )
                }
                AssistChip(
                    onClick = onOpenModels,
                    label = { Text("Models", style = MaterialTheme.typography.labelMedium) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = JarvisColors.SurfaceElevated,
                        labelColor = JarvisColors.Cyan
                    ),
                    border = BorderStroke(1.dp, JarvisColors.Cyan.copy(alpha = 0.4f))
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings and Memory",
                        tint = JarvisColors.TextSecondary
                    )
                }
            }
        }

        if (!firebaseReady && !hasLocalModelLoaded) {
            Surface(
                color = Color(0xFF231B0E),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, JarvisColors.Amber.copy(alpha = 0.55f)),
                onClick = onOpenModels
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = JarvisColors.Amber, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Tap here to download a free offline open-source model (Qwen3), or add google-services.json for Gemini Cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick routine chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickRoutinePrompts.forEach { prompt ->
                AssistChip(
                    onClick = { if (!isSending) onSendMessage(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelMedium) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = JarvisColors.SurfaceElevated,
                        labelColor = JarvisColors.TextPrimary
                    ),
                    border = BorderStroke(1.dp, JarvisColors.SurfaceBorder)
                )
            }
        }

        // Messages + pinned sensitive action confirmations
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubble(message = msg)
            }

            if (pendingActions.isNotEmpty()) {
                items(pendingActions, key = { "confirm_${it.id}" }) { action ->
                    ConfirmationCard(
                        action = action,
                        onConfirm = onConfirmAction,
                        onCancel = onCancelAction
                    )
                }
            }
        }

        // Composer bar
        Surface(
            color = JarvisColors.Surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onOpenVoice,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(JarvisColors.Teal.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Start Live Voice",
                        tint = JarvisColors.Teal
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask Jarvis in Tamil, English or Tanglish…", style = MaterialTheme.typography.bodySmall) },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isSending) {
                                onSendMessage(inputText.trim())
                                inputText = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisColors.Cyan,
                        unfocusedBorderColor = JarvisColors.SurfaceBorder,
                        focusedContainerColor = JarvisColors.SurfaceElevated,
                        unfocusedContainerColor = JarvisColors.SurfaceElevated
                    ),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank() && !isSending) {
                            onSendMessage(inputText.trim())
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank() && !isSending,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (inputText.isNotBlank() && !isSending) JarvisColors.Cyan else JarvisColors.SurfaceElevated)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = if (inputText.isNotBlank() && !isSending) Color(0xFF04131E) else JarvisColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == MessageRole.USER
    val isSystem = message.role == MessageRole.SYSTEM

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = when {
            isUser -> Arrangement.End
            isSystem -> Arrangement.Center
            else -> Arrangement.Start
        }
    ) {
        val bubbleColor = when {
            message.isWarning -> Color(0xFF281B0F)
            isUser -> JarvisColors.UserBubble
            isSystem -> JarvisColors.SurfaceElevated
            else -> JarvisColors.JarvisBubble
        }
        val borderColor = when {
            message.isWarning -> JarvisColors.Amber.copy(alpha = 0.7f)
            isUser -> JarvisColors.Cyan.copy(alpha = 0.35f)
            else -> JarvisColors.SurfaceBorder
        }
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = bubbleColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (message.source == MessageSource.VOICE && !isSystem) {
                    Text(
                        text = if (isUser) "Voice · Abbas" else "Voice · Jarvis",
                        style = MaterialTheme.typography.labelMedium,
                        color = JarvisColors.Teal,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isWarning) Color(0xFFFDE68A) else JarvisColors.TextPrimary
                )
            }
        }
    }
}
