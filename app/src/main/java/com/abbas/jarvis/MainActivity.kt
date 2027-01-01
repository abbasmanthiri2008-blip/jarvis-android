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
import androidx.compose.material.icons.rounded.GraphicEq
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
import com.abbas.jarvis.ui.JarvisViewModel
import com.abbas.jarvis.ui.screens.ChatScreen
import com.abbas.jarvis.ui.screens.MemorySettingsSheet
import com.abbas.jarvis.ui.screens.PlannerScreen
import com.abbas.jarvis.ui.screens.VoiceScreen
import com.abbas.jarvis.ui.theme.JarvisColors
import com.abbas.jarvis.ui.theme.JarvisTheme

private enum class JarvisTab(val label: String) {
    CHAT("Chat"),
    VOICE("Voice"),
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
        if (granted && vm.firebaseReady) {
            vm.toggleLiveVoice()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val messages by vm.messages.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val memories by vm.memories.collectAsState()
    val pendingActions by vm.pendingActions.collectAsState()
    val faceState by vm.faceState.collectAsState()
    val isSending by vm.isSending.collectAsState()

    val voiceConnectionState by vm.voiceConnectionState.collectAsState()
    val voiceTranscript by vm.voiceTranscript.collectAsState()
    val voiceAudioLevel by vm.voiceAudioLevel.collectAsState()
    val isJarvisSpeaking by vm.isJarvisSpeaking.collectAsState()
    val voiceStatusMessage by vm.voiceStatusMessage.collectAsState()

    Scaffold(
        containerColor = JarvisColors.Obsidian,
        bottomBar = {
            NavigationBar(containerColor = JarvisColors.Surface) {
                JarvisTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        JarvisTab.CHAT -> Icons.Rounded.ChatBubbleOutline
                        JarvisTab.VOICE -> Icons.Rounded.GraphicEq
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
                    onSendMessage = vm::sendTextMessage,
                    onOpenVoice = { currentTab = JarvisTab.VOICE },
                    onOpenSettings = { showSettingsSheet = true },
                    onConfirmAction = vm::confirmSensitiveAction,
                    onCancelAction = vm::cancelSensitiveAction
                )

                JarvisTab.VOICE -> VoiceScreen(
                    connectionState = voiceConnectionState,
                    faceState = faceState,
                    audioLevel = voiceAudioLevel,
                    transcript = voiceTranscript,
                    statusMessage = voiceStatusMessage,
                    isJarvisSpeaking = isJarvisSpeaking,
                    pendingActions = pendingActions,
                    firebaseReady = vm.firebaseReady,
                    hasMicPermission = hasMicPermission,
                    onRequestMicPermission = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onToggleLiveSession = {
                        if (!hasMicPermission) {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            vm.toggleLiveVoice()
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
