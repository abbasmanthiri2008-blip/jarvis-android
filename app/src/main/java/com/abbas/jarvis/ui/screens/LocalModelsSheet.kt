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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.AiEngineMode
import com.abbas.jarvis.data.LocalBackendMode
import com.abbas.jarvis.data.LocalModelSpec
import com.abbas.jarvis.data.ModelDownloadState
import com.abbas.jarvis.local.LocalModelCatalog
import com.abbas.jarvis.ui.theme.JarvisColors

@Composable
fun LocalModelsSheet(
    aiEngineMode: AiEngineMode,
    localBackend: LocalBackendMode,
    models: List<LocalModelSpec>,
    downloadedIds: Set<String>,
    selectedModelId: String?,
    loadedModelName: String?,
    isLoadingModel: Boolean,
    downloads: Map<String, ModelDownloadState>,
    importStatus: String?,
    lastError: String?,
    freeStorageBytes: Long,
    firebaseReady: Boolean,
    onSelectEngineMode: (AiEngineMode) -> Unit,
    onSelectBackend: (LocalBackendMode) -> Unit,
    onDownloadModel: (LocalModelSpec) -> Unit,
    onCancelDownload: (String) -> Unit,
    onLoadModel: (LocalModelSpec) -> Unit,
    onRequestDeleteModel: (LocalModelSpec) -> Unit,
    onImportModelClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = JarvisColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = JarvisColors.Cyan)
                    Text("Local Open-Source Models", style = MaterialTheme.typography.titleMedium, color = JarvisColors.TextPrimary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = JarvisColors.TextSecondary)
                }
            }

            // Engine Mode Selector
            Text("AI Engine Mode", style = MaterialTheme.typography.labelMedium, color = JarvisColors.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiEngineMode.entries.forEach { mode ->
                    FilterChip(
                        selected = aiEngineMode == mode,
                        onClick = { onSelectEngineMode(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            if (!firebaseReady && aiEngineMode == AiEngineMode.CLOUD) {
                Text(
                    text = "Gemini Cloud needs app/google-services.json. Switch to Auto or Local (Offline) to run on-device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisColors.Amber
                )
            }

            // Compute Backend Selector
            Text("Local Compute Backend", style = MaterialTheme.typography.labelMedium, color = JarvisColors.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LocalBackendMode.entries.forEach { backend ->
                    FilterChip(
                        selected = localBackend == backend,
                        onClick = { onSelectBackend(backend) },
                        label = { Text(backend.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            // Active status banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = JarvisColors.SurfaceElevated,
                border = BorderStroke(1.dp, if (loadedModelName != null) JarvisColors.Emerald.copy(alpha = 0.5f) else JarvisColors.SurfaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isLoadingModel) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = JarvisColors.Cyan)
                    } else {
                        Icon(
                            imageVector = if (loadedModelName != null) Icons.Rounded.CheckCircle else Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = if (loadedModelName != null) JarvisColors.Emerald else JarvisColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isLoadingModel -> "Loading local model into memory…"
                                loadedModelName != null -> "Loaded: $loadedModelName"
                                else -> "No local model loaded"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisColors.TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Free storage: ${LocalModelCatalog.formatBytes(freeStorageBytes)} · LiteRT-LM on-device",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisColors.TextSecondary
                        )
                    }
                }
            }

            if (!lastError.isNullOrBlank()) {
                Text(lastError, style = MaterialTheme.typography.bodySmall, color = JarvisColors.Rose)
            }
            if (!importStatus.isNullOrBlank()) {
                Text(importStatus, style = MaterialTheme.typography.bodySmall, color = JarvisColors.Cyan)
            }

            // Model cards
            models.forEach { spec ->
                val isDownloaded = downloadedIds.contains(spec.id)
                val isSelected = selectedModelId == spec.id
                val dl = downloads[spec.id]
                ModelCard(
                    spec = spec,
                    isDownloaded = isDownloaded,
                    isActive = isSelected && loadedModelName != null,
                    downloadState = dl,
                    onDownload = { onDownloadModel(spec) },
                    onCancel = { onCancelDownload(spec.id) },
                    onLoad = { onLoadModel(spec) },
                    onDelete = { onRequestDeleteModel(spec) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Import custom .litertlm file
            OutlinedButton(
                onClick = onImportModelClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, JarvisColors.Cyan.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = JarvisColors.Cyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import custom .litertlm model from device", color = JarvisColors.Cyan)
            }

            Text(
                text = "All built-in options are open-source Apache 2.0 models from Hugging Face litert-community (direct download, no account required). Deleting a model always asks for Confirm.",
                style = MaterialTheme.typography.bodySmall,
                color = JarvisColors.TextMuted
            )
        }
    }
}

@Composable
private fun ModelCard(
    spec: LocalModelSpec,
    isDownloaded: Boolean,
    isActive: Boolean,
    downloadState: ModelDownloadState?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = JarvisColors.SurfaceElevated,
        border = BorderStroke(
            1.dp,
            when {
                isActive -> JarvisColors.Emerald.copy(alpha = 0.7f)
                spec.isRecommended -> JarvisColors.Cyan.copy(alpha = 0.45f)
                else -> JarvisColors.SurfaceBorder
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = spec.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = JarvisColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisColors.Cyan.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = spec.license,
                        style = MaterialTheme.typography.labelMedium,
                        color = JarvisColors.Cyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = "${LocalModelCatalog.formatBytes(spec.sizeBytes)} · ${spec.minRamGb}GB+ RAM",
                style = MaterialTheme.typography.labelMedium,
                color = JarvisColors.Teal
            )

            Text(
                text = spec.summary,
                style = MaterialTheme.typography.bodySmall,
                color = JarvisColors.TextSecondary
            )

            if (downloadState?.isDownloading == true) {
                LinearProgressIndicator(
                    progress = { downloadState.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    color = JarvisColors.Cyan,
                    trackColor = JarvisColors.SurfaceBorder
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${LocalModelCatalog.formatBytes(downloadState.bytesDownloaded)} / ${LocalModelCatalog.formatBytes(downloadState.totalBytes)} (${(downloadState.progress * 100).toInt()}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextSecondary
                    )
                    OutlinedButton(onClick = onCancel, shape = RoundedCornerShape(10.dp)) {
                        Text("Cancel", color = JarvisColors.Rose)
                    }
                }
            } else {
                if (!downloadState?.errorMessage.isNullOrBlank()) {
                    Text(downloadState?.errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = JarvisColors.Rose)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isDownloaded) {
                        Button(
                            onClick = onLoad,
                            enabled = !isActive,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isActive) JarvisColors.Emerald else JarvisColors.Cyan,
                                contentColor = Color(0xFF04131E)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isActive) "Active" else "Use Model", fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete model (confirm required)", tint = JarvisColors.Rose)
                        }
                    } else {
                        Button(
                            onClick = onDownload,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.Cyan, contentColor = Color(0xFF04131E)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download (${LocalModelCatalog.formatBytes(spec.sizeBytes)})", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
