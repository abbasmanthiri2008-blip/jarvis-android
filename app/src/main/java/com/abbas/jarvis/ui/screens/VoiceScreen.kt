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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.JarvisFaceState
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.data.TranscriptEntry
import com.abbas.jarvis.data.VoiceConnectionState
import com.abbas.jarvis.ui.components.ConfirmationCard
import com.abbas.jarvis.ui.components.JarvisFace
import com.abbas.jarvis.ui.theme.JarvisColors

@Composable
fun VoiceScreen(
    connectionState: VoiceConnectionState,
    faceState: JarvisFaceState,
    audioLevel: Float,
    transcript: List<TranscriptEntry>,
    statusMessage: String?,
    isJarvisSpeaking: Boolean,
    pendingActions: List<SensitiveAction>,
    firebaseReady: Boolean,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onToggleLiveSession: () -> Unit,
    onInterruptJarvis: () -> Unit,
    onManualReconnect: () -> Unit,
    onConfirmAction: (SensitiveAction) -> Unit,
    onCancelAction: (SensitiveAction) -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(transcript.size) {
        if (transcript.isNotEmpty()) {
            listState.animateScrollToItem(transcript.lastIndex)
        }
    }

    val isActive = connectionState == VoiceConnectionState.CONNECTED ||
        connectionState == VoiceConnectionState.CONNECTING ||
        connectionState == VoiceConnectionState.RECONNECTING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Status pill
        val statusColor = when (connectionState) {
            VoiceConnectionState.CONNECTED -> JarvisColors.Emerald
            VoiceConnectionState.CONNECTING, VoiceConnectionState.RECONNECTING -> JarvisColors.Amber
            VoiceConnectionState.ERROR -> JarvisColors.Rose
            VoiceConnectionState.DISCONNECTED -> JarvisColors.TextMuted
        }
        val statusText = when (connectionState) {
            VoiceConnectionState.CONNECTED -> "Live · Charon voice"
            VoiceConnectionState.CONNECTING -> "Connecting to Gemini Live…"
            VoiceConnectionState.RECONNECTING -> "Reconnecting session…"
            VoiceConnectionState.ERROR -> "Session disconnected"
            VoiceConnectionState.DISCONNECTED -> "Voice ready · Charon"
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = statusColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Animated Jarvis face (tap to interrupt while speaking)
        JarvisFace(
            state = faceState,
            audioLevel = audioLevel,
            size = 190.dp,
            onTap = {
                if (isJarvisSpeaking) {
                    onInterruptJarvis()
                }
            }
        )

        Text(
            text = when {
                pendingActions.isNotEmpty() -> "Voice alone is not enough — tap Confirm below"
                isJarvisSpeaking -> "Speaking… tap face or Interrupt to cut in"
                connectionState == VoiceConnectionState.CONNECTED -> "Listening to Abbas (Tamil / English / Tanglish)…"
                connectionState == VoiceConnectionState.RECONNECTING -> "Connection dropped — reconnecting smoothly…"
                !hasMicPermission -> "Microphone permission needed for live voice"
                !firebaseReady -> "Add google-services.json to enable Gemini Live API"
                else -> "Tap the mic button to start a live conversation"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (pendingActions.isNotEmpty()) JarvisColors.Amber else JarvisColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (connectionState == VoiceConnectionState.ERROR) JarvisColors.Rose else JarvisColors.TextMuted,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Sensitive action Confirmation card pinned above transcript
        if (pendingActions.isNotEmpty()) {
            pendingActions.take(1).forEach { action ->
                ConfirmationCard(
                    action = action,
                    onConfirm = onConfirmAction,
                    onCancel = onCancelAction,
                    modifier = Modifier.padding(bottom = 10.dp)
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
                        text = "Live transcript appears here.\nTry: \"Jarvis, innaiku plan podu\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Controls row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
            } else if (connectionState == VoiceConnectionState.ERROR) {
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Allow Microphone", fontWeight = FontWeight.SemiBold)
                }
            } else {
                FilledIconButton(
                    onClick = onToggleLiveSession,
                    enabled = firebaseReady,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isActive) JarvisColors.Rose else JarvisColors.Cyan,
                        contentColor = if (isActive) Color.White else Color(0xFF04131E),
                        disabledContainerColor = JarvisColors.SurfaceElevated,
                        disabledContentColor = JarvisColors.TextMuted
                    )
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (isActive) "Stop live voice" else "Start live voice",
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}
