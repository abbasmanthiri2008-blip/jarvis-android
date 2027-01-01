package com.abbas.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.MemoryItem
import com.abbas.jarvis.ui.theme.JarvisColors

@Composable
fun MemorySettingsSheet(
    firebaseReady: Boolean,
    appCheckProvider: String,
    memories: List<MemoryItem>,
    onAddMemory: (String) -> Unit,
    onForgetMemory: (MemoryItem) -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit
) {
    var newMemory by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = JarvisColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Jarvis Settings & Memory", style = MaterialTheme.typography.headlineSmall, color = JarvisColors.TextPrimary)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = JarvisColors.TextSecondary)
                }
            }

            // Firebase AI Logic + App Check status
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = JarvisColors.SurfaceElevated,
                border = BorderStroke(1.dp, if (firebaseReady) JarvisColors.Emerald.copy(alpha = 0.5f) else JarvisColors.Amber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (firebaseReady) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (firebaseReady) JarvisColors.Emerald else JarvisColors.Amber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (firebaseReady) "Firebase AI Logic Connected" else "Firebase Setup Required",
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisColors.TextPrimary
                        )
                    }
                    Text(
                        text = if (firebaseReady) {
                            "Text: gemini-3.8-flash · Live Voice: gemini-4-live (Charon)\nApp Check: $appCheckProvider"
                        } else {
                            "Add your real google-services.json into app/, enable Firebase AI Logic (Gemini Developer API), and enforce App Check in Firebase Console."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextSecondary
                    )
                }
            }

            // Voice & Safety summary
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = JarvisColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = JarvisColors.Cyan, modifier = Modifier.size(18.dp))
                        Text("Voice Mode: Charon (Gemini Live API)", style = MaterialTheme.typography.titleSmall, color = JarvisColors.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = JarvisColors.Amber, modifier = Modifier.size(18.dp))
                        Text("Sensitive actions always require tapping Confirm", style = MaterialTheme.typography.bodySmall, color = JarvisColors.TextSecondary)
                    }
                }
            }

            // Memory section
            Text("Saved Memory (Non-secret only)", style = MaterialTheme.typography.titleMedium, color = JarvisColors.TextPrimary)
            Text(
                text = "Jarvis remembers routines, preferences, and notes — never OTP, PIN, password, card, or bank numbers.",
                style = MaterialTheme.typography.bodySmall,
                color = JarvisColors.TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newMemory,
                    onValueChange = { newMemory = it },
                    placeholder = { Text("e.g., Prefer morning study at 6:30 AM") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newMemory.isNotBlank()) {
                            onAddMemory(newMemory.trim())
                            newMemory = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.Cyan, contentColor = Color(0xFF04131E))
                ) {
                    Text("Save")
                }
            }

            if (memories.isEmpty()) {
                Text("No saved memories yet.", style = MaterialTheme.typography.bodySmall, color = JarvisColors.TextMuted)
            } else {
                memories.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = JarvisColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(onClick = { onForgetMemory(item) }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Forget this",
                                    tint = JarvisColors.Rose,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedButton(
                onClick = {
                    onClearChat()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, JarvisColors.SurfaceBorder)
            ) {
                Text("Clear Chat History", color = JarvisColors.TextSecondary, fontWeight = FontWeight.Medium)
            }
        }
    }
}
