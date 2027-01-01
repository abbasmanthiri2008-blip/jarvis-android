package com.abbas.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.JarvisFaceState
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.data.TranscriptEntry
import com.abbas.jarvis.data.VoiceConnectionState
import com.abbas.jarvis.data.VoiceInputLocale
import com.abbas.jarvis.ui.components.ConfirmationCard
import com.abbas.jarvis.ui.components.JarvisAvatar
import com.abbas.jarvis.ui.theme.JarvisColors

@Composable
fun VoiceScreen(
    useCloudVoiceNow: Boolean,
    activeEngineLabel: String,
    hasLocalModelLoaded: Boolean,
    connectionState: VoiceConnectionState,
    isOfflineListening: Boolean,
    faceState: JarvisFaceState,
    audioLevel: Float,
    transcript: List<TranscriptEntry>,
    statusMessage: String?,
    isJarvisSpeaking: Boolean,
    voiceLocale: VoiceInputLocale,
    pendingActions: List<SensitiveAction>,
    firebaseReady: Boolean,
    hasMicPermission: Boolean,
    onToggleVoiceLocale: () -> Unit,
    onOpenModels: () -> Unit,
    onSendTypedToAvatar: (String) -> Unit,
    onRequestMicPermission: () -> Unit,
    onToggleLiveSession: () -> Unit,
    onInterruptJarvis: () -> Unit,
    onManualReconnect: () -> Unit,
    onConfirmAction: (SensitiveAction) -> Unit,
    onCancelAction: (SensitiveAction) -> Unit
) {
    val listState = rememberLazyListState()
    var showTypeBox by remember { mutableStateOf(false) }
    var typedText by remember { mutableStateOf("") }

    LaunchedEffect(transcript.size) {
        if (transcript.isNotEmpty()) {
            listState.animateScrollToItem(transcript.lastIndex)
        }
    }

    val isMicActive = if (useCloudVoiceNow) {
        connectionState == VoiceConnectionState.CONNECTED ||
            connectionState == VoiceConnectionState.CONNECTING ||
            connectionState == VoiceConnectionState.RECONNECTING
    } else {
        isOfflineListening
    }

    val canUseMic = if (useCloudVoiceNow) firebaseReady else hasLocalModelLoaded

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top row: Active Engine / Models pill + Voice language toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pillColor = when {
                useCloudVoiceNow && connectionState == VoiceConnectionState.CONNECTED -> JarvisColors.Emerald
                !useCloudVoiceNow && hasLocalModelLoaded -> JarvisColors.Teal
                connectionState == VoiceConnectionState.RECONNECTING -> JarvisColors.Amber
                else -> JarvisColors.Amber
            }
            Surface(
                onClick = onOpenModels,
                shape = RoundedCornerShape(20.dp),
                color = pillColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, pillColor.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = pillColor, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (useCloudVoiceNow && connectionState == VoiceConnectionState.CONNECTED) {
                            "Live · Charon"
                        } else {
                            activeEngineLabel
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = pillColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (!useCloudVoiceNow) {
                Surface(
                    onClick = onToggleVoiceLocale,
                    shape = RoundedCornerShape(20.dp),
                    color = JarvisColors.SurfaceElevated,
                    border = BorderStroke(1.dp, JarvisColors.SurfaceBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = JarvisColors.Cyan, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (voiceLocale == VoiceInputLocale.TAMIL) "தமிழ்" else "EN / Tanglish",
                            style = MaterialTheme.typography.labelMedium,
                            color = JarvisColors.TextPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Expressive speaking holographic Jarvis Avatar (tap to interrupt while speaking)
        JarvisAvatar(
            state = faceState,
            audioLevel = audioLevel,
            size = 248.dp,
            onTap = {
                if (isJarvisSpeaking) {
                    onInterruptJarvis()
                }
            }
        )

        Text(
            text = when {
                pendingActions.isNotEmpty() -> "Voice alone is not enough — tap Confirm below"
                isJarvisSpeaking -> "Jarvis is speaking… tap avatar or Interrupt"
                isOfflineListening -> "Listening to Abbas (${voiceLocale.label})…"
                useCloudVoiceNow && connectionState == VoiceConnectionState.CONNECTED -> "Live with Charon — speak Tamil, English, or Tanglish"
                useCloudVoiceNow && connectionState == VoiceConnectionState.RECONNECTING -> "Connection dropped — reconnecting smoothly…"
                !useCloudVoiceNow && !hasLocalModelLoaded -> "Tap the top chip to download an offline open-source model"
                !hasMicPermission -> "Allow microphone permission to talk with Jarvis Avatar"
                else -> "Tap the mic to speak with Jarvis"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (pendingActions.isNotEmpty()) JarvisColors.Amber else JarvisColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (connectionState == VoiceConnectionState.ERROR) JarvisColors.Rose else JarvisColors.TextMuted,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (pendingActions.isNotEmpty()) {
            pendingActions.take(1).forEach { action ->
                ConfirmationCard(
                    action = action,
                    onConfirm = onConfirmAction,
                    onCancel = onCancelAction,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }

        // Live transcript area
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.SurfaceBorder)
        ) {
            if (transcript.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (useCloudVoiceNow) {
                            "Cloud Live transcript (Charon voice).\nTry: \"Jarvis, innaiku plan podu\""
                        } else {
                            "Offline Avatar transcript (on-device model + TTS).\nTap Mic to talk or Type below."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(transcript, key = { it.id }) { entry ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (entry.isUser) Alignment.End else Alignment.Start
                        ) {
                            Text(
                                text = buildString {
                                    append(if (entry.isUser) "Abbas" else "Jarvis")
                                    if (entry.wasInterrupted) append(" · interrupted")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (entry.isUser) JarvisColors.Teal else JarvisColors.Cyan
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (entry.isUser) JarvisColors.UserBubble else JarvisColors.SurfaceElevated
                            ) {
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showTypeBox) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = typedText,
                    onValueChange = { typedText = it },
                    placeholder = { Text("Type for Avatar to speak…", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (typedText.isNotBlank()) {
                                onSendTypedToAvatar(typedText.trim())
                                typedText = ""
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
                        if (typedText.isNotBlank()) {
                            onSendTypedToAvatar(typedText.trim())
                            typedText = ""
                        }
                    },
                    enabled = typedText.isNotBlank(),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (typedText.isNotBlank()) JarvisColors.Cyan else JarvisColors.SurfaceElevated)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send to Avatar",
                        tint = if (typedText.isNotBlank()) Color(0xFF04131E) else JarvisColors.TextMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bottom controls row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Toggle quick text-to-avatar box
            FilledIconButton(
                onClick = { showTypeBox = !showTypeBox },
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (showTypeBox) JarvisColors.Cyan.copy(alpha = 0.22f) else JarvisColors.SurfaceElevated,
                    contentColor = if (showTypeBox) JarvisColors.Cyan else JarvisColors.TextSecondary
                )
            ) {
                Icon(Icons.Rounded.Keyboard, contentDescription = "Type to Avatar")
            }

            if (isJarvisSpeaking) {
                OutlinedButton(
                    onClick = onInterruptJarvis,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, JarvisColors.Amber.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Rounded.PanTool, contentDescription = null, tint = JarvisColors.Amber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Interrupt", color = JarvisColors.Amber)
                }
            } else if (useCloudVoiceNow && connectionState == VoiceConnectionState.ERROR) {
                OutlinedButton(
                    onClick = onManualReconnect,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, JarvisColors.Cyan.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = JarvisColors.Cyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reconnect", color = JarvisColors.Cyan)
                }
            }

            if (!hasMicPermission) {
                Button(
                    onClick = onRequestMicPermission,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisColors.Cyan,
                        contentColor = Color(0xFF04131E)
                    )
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Allow Mic", fontWeight = FontWeight.SemiBold)
                }
            } else {
                FilledIconButton(
                    onClick = {
                        if (!canUseMic && !useCloudVoiceNow) {
                            onOpenModels()
                        } else {
                            onToggleLiveSession()
                        }
                    },
                    enabled = canUseMic || !useCloudVoiceNow,
                    modifier = Modifier.size(68.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isMicActive) JarvisColors.Rose else JarvisColors.Cyan,
                        contentColor = if (isMicActive) Color.White else Color(0xFF04131E),
                        disabledContainerColor = JarvisColors.SurfaceElevated,
                        disabledContentColor = JarvisColors.TextMuted
                    )
                ) {
                    Icon(
                        imageVector = if (isMicActive) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (isMicActive) "Stop listening" else "Talk to Jarvis Avatar",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Models quick button
            FilledIconButton(
                onClick = onOpenModels,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = JarvisColors.SurfaceElevated,
                    contentColor = JarvisColors.Cyan
                )
            ) {
                Icon(Icons.Rounded.Memory, contentDescription = "Open Local Models")
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}
