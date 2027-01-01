package com.abbas.jarvis

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.abbas.jarvis.ai.AppCheckInstaller
import com.abbas.jarvis.data.VoiceInputLocale
import com.abbas.jarvis.ui.JarvisViewModel
import com.abbas.jarvis.ui.screens.ChatScreen
import com.abbas.jarvis.ui.screens.LocalModelsSheet
import com.abbas.jarvis.ui.screens.MemorySettingsSheet
import com.abbas.jarvis.ui.screens.PlannerScreen
import com.abbas.jarvis.ui.screens.VoiceScreen
import com.abbas.jarvis.ui.theme.JarvisColors
import com.abbas.jarvis.ui.theme.JarvisTheme

private enum class JarvisTab(val label: String) {
    CHAT("Chat"),
    AVATAR("Avatar"),
    PLANNER("Planner")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvisTheme {
                JarvisAppRoot()
            }
        }
    }
}

@Composable
private fun JarvisAppRoot(vm: JarvisViewModel = viewModel()) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(JarvisTab.CHAT) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showModelsSheet by remember { mutableStateOf(false) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            vm.toggleAvatarVoice()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val modelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importLocalModel(uri)
        }
    }

    val messages by vm.messages.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val memories by vm.memories.collectAsState()
    val pendingActions by vm.pendingActions.collectAsState()
    val faceState by vm.faceState.collectAsState()
    val isSending by vm.isSending.collectAsState()

    val aiEngineMode by vm.aiEngineMode.collectAsState()
    val localBackend by vm.localBackend.collectAsState()
    val allModels by vm.allModels.collectAsState()
    val downloadedIds by vm.downloadedModelIds.collectAsState()
    val selectedModelId by vm.selectedModelId.collectAsState()
    val loadedLocalModelName by vm.loadedLocalModelName.collectAsState()
    val isLoadingLocalModel by vm.isLoadingLocalModel.collectAsState()
    val modelDownloads by vm.modelDownloads.collectAsState()
    val modelImportStatus by vm.modelImportStatus.collectAsState()
    val localModelError by vm.localModelError.collectAsState()
    val activeEngineLabel by vm.activeEngineLabel.collectAsState()

    val useCloudVoiceNow by vm.useCloudVoiceNow.collectAsState()
    val voiceConnectionState by vm.voiceConnectionState.collectAsState()
    val isOfflineListening by vm.isOfflineListening.collectAsState()
    val voiceLocale by vm.voiceInputLocale.collectAsState()
    val voiceTranscript by vm.voiceTranscript.collectAsState()
    val avatarAudioLevel by vm.avatarAudioLevel.collectAsState()
    val isJarvisSpeaking by vm.isJarvisSpeaking.collectAsState()
    val avatarStatusMessage by vm.avatarStatusMessage.collectAsState()

    Scaffold(
        containerColor = JarvisColors.Obsidian,
        bottomBar = {
            NavigationBar(containerColor = JarvisColors.Surface) {
                JarvisTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        JarvisTab.CHAT -> Icons.Rounded.ChatBubbleOutline
                        JarvisTab.AVATAR -> Icons.Rounded.Face
                        JarvisTab.PLANNER -> Icons.Rounded.CalendarMonth
                    }
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = {
                            if (tab == JarvisTab.CHAT && pendingActions.isNotEmpty()) {
                                BadgedBox(badge = { Badge { Text("${pendingActions.size}") } }) {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = JarvisColors.Cyan,
                            selectedTextColor = JarvisColors.Cyan,
                            indicatorColor = JarvisColors.Cyan.copy(alpha = 0.14f),
                            unselectedIconColor = JarvisColors.TextMuted,
                            unselectedTextColor = JarvisColors.TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                JarvisTab.CHAT -> ChatScreen(
                    messages = messages,
                    pendingActions = pendingActions,
                    faceState = faceState,
                    isSending = isSending,
                    firebaseReady = vm.firebaseReady,
                    activeEngineLabel = activeEngineLabel,
                    hasLocalModelLoaded = loadedLocalModelName != null,
                    onSendMessage = { vm.sendTextMessage(it, speakWithAvatar = false) },
                    onOpenVoice = { currentTab = JarvisTab.AVATAR },
                    onOpenModels = { showModelsSheet = true },
                    onOpenSettings = { showSettingsSheet = true },
                    onConfirmAction = vm::confirmSensitiveAction,
                    onCancelAction = vm::cancelSensitiveAction
                )

                JarvisTab.AVATAR -> VoiceScreen(
                    useCloudVoiceNow = useCloudVoiceNow,
                    activeEngineLabel = activeEngineLabel,
                    hasLocalModelLoaded = loadedLocalModelName != null,
                    connectionState = voiceConnectionState,
                    isOfflineListening = isOfflineListening,
                    faceState = faceState,
                    audioLevel = avatarAudioLevel,
                    transcript = voiceTranscript,
                    statusMessage = avatarStatusMessage,
                    isJarvisSpeaking = isJarvisSpeaking,
                    voiceLocale = voiceLocale,
                    pendingActions = pendingActions,
                    firebaseReady = vm.firebaseReady,
                    hasMicPermission = hasMicPermission,
                    onToggleVoiceLocale = {
                        val next = if (voiceLocale == VoiceInputLocale.AUTO_EN_IN) {
                            VoiceInputLocale.TAMIL
                        } else {
                            VoiceInputLocale.AUTO_EN_IN
                        }
                        vm.setVoiceInputLocale(next)
                    },
                    onOpenModels = { showModelsSheet = true },
                    onSendTypedToAvatar = { text -> vm.sendTextMessage(text, speakWithAvatar = true) },
                    onRequestMicPermission = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onToggleLiveSession = {
                        if (!hasMicPermission) {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            vm.toggleAvatarVoice()
                        }
                    },
                    onInterruptJarvis = vm::interruptJarvis,
                    onManualReconnect = vm::manualReconnectVoice,
                    onConfirmAction = vm::confirmSensitiveAction,
                    onCancelAction = vm::cancelSensitiveAction
                )

                JarvisTab.PLANNER -> PlannerScreen(
                    tasks = tasks,
                    pendingActions = pendingActions,
                    onAddTask = { title, notes, due, priority, category, reminder ->
                        if (reminder && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        vm.addTask(title, notes, due, priority, category, reminder)
                    },
                    onToggleComplete = vm::toggleTaskComplete,
                    onRequestDeleteTask = vm::requestDeleteTask,
                    onConfirmAction = vm::confirmSensitiveAction,
                    onCancelAction = vm::cancelSensitiveAction,
                    onQuickPlanWithJarvis = { prompt ->
                        currentTab = JarvisTab.CHAT
                        vm.sendTextMessage(prompt)
                    }
                )
            }
        }
    }

    if (showModelsSheet) {
        LocalModelsSheet(
            aiEngineMode = aiEngineMode,
            localBackend = localBackend,
            models = allModels,
            downloadedIds = downloadedIds,
            selectedModelId = selectedModelId,
            loadedModelName = loadedLocalModelName,
            isLoadingModel = isLoadingLocalModel,
            downloads = modelDownloads,
            importStatus = modelImportStatus,
            lastError = localModelError,
            freeStorageBytes = vm.freeStorageBytes,
            firebaseReady = vm.firebaseReady,
            onSelectEngineMode = vm::setAiEngineMode,
            onSelectBackend = vm::setLocalBackend,
            onDownloadModel = vm::downloadModel,
            onCancelDownload = vm::cancelModelDownload,
            onLoadModel = vm::loadLocalModel,
            onRequestDeleteModel = vm::requestDeleteModel,
            onImportModelClick = {
                modelImportLauncher.launch(arrayOf("*/*"))
            },
            onDismiss = { showModelsSheet = false }
        )
    }

    if (showSettingsSheet) {
        MemorySettingsSheet(
            firebaseReady = vm.firebaseReady,
            appCheckProvider = AppCheckInstaller.PROVIDER_NAME,
            memories = memories,
            onAddMemory = vm::addMemory,
            onForgetMemory = vm::forgetMemory,
            onClearChat = vm::clearChat,
            onDismiss = { showSettingsSheet = false }
        )
    }
}
