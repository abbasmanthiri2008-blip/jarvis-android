package com.abbas.jarvis.ai

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import com.abbas.jarvis.data.ActionOrigin
import com.abbas.jarvis.data.MemoryItem
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.data.TranscriptEntry
import com.abbas.jarvis.data.VoiceConnectionState
import com.abbas.jarvis.domain.JarvisPrompt
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerGoAway
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Real-time Gemini Live API voice controller using Firebase AI Logic + App Check.
 *
 * Features:
 * - Uses model `gemini-4-live` with prebuilt voice `Charon` and the exact Jarvis system instruction
 * - Full-duplex 16 kHz PCM16 mic input with AcousticEchoCanceler / NoiseSuppressor
 * - 24 kHz PCM16 audio output with real-time RMS metering for the animated face
 * - Barge-in / interruption support (server `interrupted` event + manual tap-to-interrupt)
 * - Live input & output audio transcriptions
 * - Automatic exponential-backoff reconnection on LiveServerGoAway or network drops
 * - Enforces on-screen Confirm button for sensitive actions (voice alone never approves)
 */
class JarvisVoiceController(
    private val context: Context,
    private val toolExecutor: JarvisToolExecutor,
    private val snapshotProvider: suspend () -> Pair<List<TaskItem>, List<MemoryItem>>,
    private val onCompletedTurnSynced: (isUser: Boolean, text: String) -> Unit
) {
    companion object {
        const val LIVE_MODEL_NAME = "gemini-4-live"
        const val VOICE_NAME = "Charon"
        private const val INPUT_SAMPLE_RATE = 16000
        private const val OUTPUT_SAMPLE_RATE = 24000
        private const val MAX_RECONNECT_ATTEMPTS = 5
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionState = MutableStateFlow(VoiceConnectionState.DISCONNECTED)
    val connectionState: StateFlow<VoiceConnectionState> = _connectionState.asStateFlow()

    private val _transcript = MutableStateFlow<List<TranscriptEntry>>(emptyList())
    val transcript: StateFlow<List<TranscriptEntry>> = _transcript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _isJarvisSpeaking = MutableStateFlow(false)
    val isJarvisSpeaking: StateFlow<Boolean> = _isJarvisSpeaking.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    @Volatile
    private var wantConnected = false

    @Volatile
    private var session: LiveSession? = null

    @Volatile
    private var suppressPlaybackUntilNextTurn = false

    private var connectionJob: Job? = null
    private var recordJob: Job? = null
    private var receiveJob: Job? = null
    private var playbackJob: Job? = null

    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioTrack: AudioTrack? = null
    private var playbackChannel = Channel<ByteArray>(capacity = Channel.UNLIMITED)

    private var activeUserTranscriptId: String? = null
    private var activeJarvisTranscriptId: String? = null
    private var reconnectAttempts = 0

    fun startSession() {
        if (!FirebaseStatus.isConfigured) {
            _connectionState.value = VoiceConnectionState.ERROR
            _statusMessage.value = "Add app/google-services.json and App Check to start Live Voice."
            return
        }
        if (wantConnected && (_connectionState.value == VoiceConnectionState.CONNECTED || _connectionState.value == VoiceConnectionState.CONNECTING)) {
            return
        }
        wantConnected = true
        reconnectAttempts = 0
        _statusMessage.value = null
        connectWithRetry(isReconnect = false)
    }

    fun manualReconnect() {
        if (!FirebaseStatus.isConfigured) return
        wantConnected = true
        reconnectAttempts = 0
        connectWithRetry(isReconnect = true)
    }

    fun stopSession() {
        wantConnected = false
        _statusMessage.value = null
        _isJarvisSpeaking.value = false
        _audioLevel.value = 0f
        connectionJob?.cancel()
        teardownActiveSession()
        finalizeOpenTranscripts(interrupted = false)
        _connectionState.value = VoiceConnectionState.DISCONNECTED
    }

    /**
     * Immediately cuts off Jarvis's spoken audio so Abbas can interrupt mid-sentence.
     */
    fun interruptJarvis() {
        suppressPlaybackUntilNextTurn = true
        flushPlaybackBuffer()
        _isJarvisSpeaking.value = false
        _audioLevel.value = 0f
        markActiveJarvisInterrupted()

        // Sending a brief realtime text cue is optional; flushing local playback stops audio immediately.
        val activeSession = session
        if (activeSession != null && _connectionState.value == VoiceConnectionState.CONNECTED) {
            scope.launch {
                try {
                    activeSession.send("Abbas interrupted. Stop speaking and listen.")
                } catch (_: Exception) {
                    // Best-effort interrupt hint; local audio is already stopped.
                }
            }
        }
    }

    /**
     * Called only after Abbas explicitly taps Confirm or Cancel on screen.
     */
    fun notifyConfirmationDecision(action: SensitiveAction, confirmed: Boolean) {
        val activeSession = session ?: return
        if (_connectionState.value != VoiceConnectionState.CONNECTED) return
        scope.launch {
            try {
                val statusWord = if (confirmed) "CONFIRMED via on-screen button" else "CANCELLED via on-screen button"
                activeSession.send(
                    "[SYSTEM UPDATE] Abbas $statusWord for '${action.title}' (this covers ONE action only)."
                )
            } catch (_: Exception) {
                // Non-fatal if socket closed during decision.
            }
        }
    }

    fun clearTranscript() {
        _transcript.value = emptyList()
        activeUserTranscriptId = null
        activeJarvisTranscriptId = null
    }

    fun release() {
        stopSession()
    }

    private fun connectWithRetry(isReconnect: Boolean) {
        connectionJob?.cancel()
        connectionJob = scope.launch {
            _connectionState.value = if (isReconnect) VoiceConnectionState.RECONNECTING else VoiceConnectionState.CONNECTING
            try {
                teardownActiveSession()
                val (tasks, memories) = snapshotProvider()
                val systemText = JarvisPrompt.buildRuntimeSystemInstruction(tasks = tasks, memories = memories)

                val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                    modelName = LIVE_MODEL_NAME,
                    generationConfig = liveGenerationConfig {
                        responseModality = ResponseModality.AUDIO
                        speechConfig = SpeechConfig(voice = Voice(VOICE_NAME))
                        inputAudioTranscription = AudioTranscriptionConfig()
                        outputAudioTranscription = AudioTranscriptionConfig()
                    },
                    systemInstruction = content { text(systemText) },
                    tools = ToolSchemas.allTools
                )

                val newSession = liveModel.connect()
                session = newSession
                suppressPlaybackUntilNextTurn = false
                reconnectAttempts = 0
                _connectionState.value = VoiceConnectionState.CONNECTED
                _statusMessage.value = if (isReconnect) "Reconnected smoothly." else null

                setupAudioMode()
                startPlaybackLoop()
                startReceiveLoop(newSession)
                startRecordingLoop(newSession)

                // If we reconnected mid-conversation, pass a brief recap so Jarvis picks up seamlessly.
                if (isReconnect && _transcript.value.isNotEmpty()) {
                    val recap = _transcript.value.takeLast(6).joinToString(" | ") {
                        "${if (it.isUser) "Abbas" else "Jarvis"}: ${it.text}"
                    }
                    newSession.send("[SESSION RESUMED after brief disconnect. Recent context: $recap]")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                handleSessionDrop("Live connection error: ${e.message ?: "Unable to connect"}")
            }
        }
    }

    private fun startReceiveLoop(activeSession: LiveSession) {
        receiveJob?.cancel()
        receiveJob = scope.launch {
            var shouldReconnect = false
            var dropReason = "Session closed by server."
            try {
                activeSession.receive().collect { message ->
                    when (message) {
                        is LiveServerContent -> handleServerContent(message)
                        is LiveServerToolCall -> handleToolCall(activeSession, message)
                        is LiveServerGoAway -> {
                            dropReason = "Refreshing live session…"
                            shouldReconnect = true
                        }
                        else -> Unit
                    }
                    if (shouldReconnect) {
                        throw ReconnectRequestedException(dropReason)
                    }
                }
                if (wantConnected) {
                    shouldReconnect = true
                    dropReason = "Connection ended unexpectedly."
                }
            } catch (_: ReconnectRequestedException) {
                shouldReconnect = wantConnected
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (wantConnected) {
                    shouldReconnect = true
                    dropReason = e.message ?: "Connection lost."
                }
            }

            if (shouldReconnect && wantConnected) {
                handleSessionDrop(dropReason)
            }
        }
    }

    private fun handleServerContent(msg: LiveServerContent) {
        if (msg.interrupted) {
            flushPlaybackBuffer()
            _isJarvisSpeaking.value = false
            markActiveJarvisInterrupted()
            suppressPlaybackUntilNextTurn = false
        }

        msg.inputTranscription?.text?.let { chunk ->
            if (chunk.isNotEmpty()) {
                appendTranscript(isUser = true, chunk = chunk, isFinished = false)
            }
        }

        msg.outputTranscription?.text?.let { chunk ->
            if (chunk.isNotEmpty()) {
                // Once Jarvis begins replying, close Abbas's open turn cleanly.
                if (activeUserTranscriptId != null) {
                    finalizeSingleTranscript(isUser = true, interrupted = false)
                }
                appendTranscript(isUser = false, chunk = chunk, isFinished = false)
            }
        }

        val parts = msg.content?.parts.orEmpty()
        for (part in parts) {
            if (part is InlineDataPart && !suppressPlaybackUntilNextTurn) {
                val pcmBytes = part.inlineData
                if (pcmBytes.isNotEmpty()) {
                    _isJarvisSpeaking.value = true
                    playbackChannel.trySend(pcmBytes)
                    _audioLevel.value = computePcm16Rms(pcmBytes)
                }
            }
        }

        if (msg.turnComplete) {
            suppressPlaybackUntilNextTurn = false
            finalizeOpenTranscripts(interrupted = false)
            _isJarvisSpeaking.value = false
            _audioLevel.value = 0f
        }
    }

    private suspend fun handleToolCall(activeSession: LiveSession, toolCall: LiveServerToolCall) {
        val responses = toolCall.functionCalls.map { call ->
            val resultJson = toolExecutor.execute(
                name = call.name,
                args = call.args,
                origin = ActionOrigin.VOICE_TOOL
            )
            FunctionResponsePart(call.name, resultJson, call.id)
        }
        try {
            activeSession.sendFunctionResponse(responses)
        } catch (e: Exception) {
            if (wantConnected) {
                handleSessionDrop("Failed to send tool result: ${e.message}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startRecordingLoop(activeSession: LiveSession) {
        recordJob?.cancel()
        recordJob = scope.launch {
            val minBuffer = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(INPUT_SAMPLE_RATE / 5)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer * 2
            )
            audioRecord = recorder

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                _statusMessage.value = "Could not open microphone."
                return@launch
            }

            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                    enabled = true
                }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(recorder.audioSessionId)?.apply {
                    enabled = true
                }
            }

            val chunkBuffer = ByteArray(1600) // ~50ms at 16 kHz mono PCM16
            try {
                recorder.startRecording()
                while (isActive && wantConnected && _connectionState.value == VoiceConnectionState.CONNECTED) {
                    val read = recorder.read(chunkBuffer, 0, chunkBuffer.size)
                    if (read > 0) {
                        val payload = chunkBuffer.copyOf(read)
                        val rms = computePcm16Rms(payload)
                        if (!_isJarvisSpeaking.value) {
                            _audioLevel.value = rms
                        }
                        try {
                            activeSession.sendAudioRealtime(
                                InlineData(payload, "audio/pcm;rate=$INPUT_SAMPLE_RATE")
                            )
                        } catch (_: Exception) {
                            break
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                releaseRecorder()
            }
        }
    }

    private fun startPlaybackLoop() {
        playbackJob?.cancel()
        playbackChannel = Channel(capacity = Channel.UNLIMITED)

        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(OUTPUT_SAMPLE_RATE / 5)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(OUTPUT_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        playbackJob = scope.launch {
            try {
                for (pcm in playbackChannel) {
                    if (!suppressPlaybackUntilNextTurn && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.write(pcm, 0, pcm.size)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                releaseTrack()
            }
        }
    }

    private fun flushPlaybackBuffer() {
        while (playbackChannel.tryReceive().isSuccess) {
            // Drain queued audio immediately
        }
        try {
            audioTrack?.let { track ->
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.pause()
                    track.flush()
                    track.play()
                }
            }
        } catch (_: Exception) {
            // Ignore race during teardown
        }
    }

    private fun handleSessionDrop(reason: String) {
        teardownActiveSession()
        if (!wantConnected) {
            _connectionState.value = VoiceConnectionState.DISCONNECTED
            return
        }
        if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
            _connectionState.value = VoiceConnectionState.ERROR
            _statusMessage.value = "$reason Tap Reconnect to try again."
            wantConnected = false
            return
        }
        reconnectAttempts++
        val delayMs = min(15_000L, 1_000L shl (reconnectAttempts - 1))
        _connectionState.value = VoiceConnectionState.RECONNECTING
        _statusMessage.value = "$reason Reconnecting ($reconnectAttempts/$MAX_RECONNECT_ATTEMPTS)…"

        connectionJob?.cancel()
        connectionJob = scope.launch {
            delay(delayMs)
            if (wantConnected) {
                connectWithRetry(isReconnect = true)
            }
        }
    }

    private fun teardownActiveSession() {
        recordJob?.cancel()
        receiveJob?.cancel()
        playbackJob?.cancel()
        playbackChannel.close()
        releaseRecorder()
        releaseTrack()
        val oldSession = session
        session = null
        if (oldSession != null) {
            scope.launch {
                try {
                    oldSession.close()
                } catch (_: Exception) {
                    // Already closed
                }
            }
        }
    }

    private fun releaseRecorder() {
        try {
            echoCanceler?.release()
            noiseSuppressor?.release()
            audioRecord?.let { rec ->
                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    try {
                        rec.stop()
                    } catch (_: Exception) {
                    }
                }
                rec.release()
            }
        } catch (_: Exception) {
        } finally {
            echoCanceler = null
            noiseSuppressor = null
            audioRecord = null
        }
    }

    private fun releaseTrack() {
        try {
            audioTrack?.let { track ->
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    try {
                        track.stop()
                    } catch (_: Exception) {
                    }
                }
                track.release()
            }
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }

    private fun setupAudioMode() {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = true
        } catch (_: Exception) {
            // Optional audio routing optimization
        }
    }

    private fun appendTranscript(isUser: Boolean, chunk: String, isFinished: Boolean) {
        val currentId = if (isUser) activeUserTranscriptId else activeJarvisTranscriptId
        if (currentId == null) {
            val entry = TranscriptEntry(isUser = isUser, text = chunk.trimStart(), isFinal = isFinished)
            if (isUser) activeUserTranscriptId = entry.id else activeJarvisTranscriptId = entry.id
            _transcript.update { (it + entry).takeLast(80) }
        } else {
            _transcript.update { list ->
                list.map { item ->
                    if (item.id == currentId) {
                        item.copy(text = (item.text + chunk).trimStart(), isFinal = isFinished)
                    } else {
                        item
                    }
                }
            }
        }

        if (isFinished) {
            val finalizedText = _transcript.value.firstOrNull { it.id == (if (isUser) activeUserTranscriptId else activeJarvisTranscriptId) }?.text.orEmpty()
            if (isUser) activeUserTranscriptId = null else activeJarvisTranscriptId = null
            if (finalizedText.isNotBlank()) {
                onCompletedTurnSynced(isUser, finalizedText)
            }
        }
    }

    private fun markActiveJarvisInterrupted() {
        val id = activeJarvisTranscriptId ?: return
        _transcript.update { list ->
            list.map { item ->
                if (item.id == id) item.copy(wasInterrupted = true, isFinal = true) else item
            }
        }
        val text = _transcript.value.firstOrNull { it.id == id }?.text.orEmpty()
        activeJarvisTranscriptId = null
        if (text.isNotBlank()) {
            onCompletedTurnSynced(false, "$text (interrupted)")
        }
    }

    private fun finalizeOpenTranscripts(interrupted: Boolean) {
        finalizeSingleTranscript(isUser = true, interrupted = false)
        finalizeSingleTranscript(isUser = false, interrupted = interrupted)
    }

    private fun finalizeSingleTranscript(isUser: Boolean, interrupted: Boolean) {
        val id = if (isUser) activeUserTranscriptId else activeJarvisTranscriptId
        if (id != null) {
            val entry = _transcript.value.firstOrNull { it.id == id }
            _transcript.update { list ->
                list.map { item ->
                    if (item.id == id) item.copy(isFinal = true, wasInterrupted = interrupted && !isUser) else item
                }
            }
            if (isUser) activeUserTranscriptId = null else activeJarvisTranscriptId = null
            if (entry != null && entry.text.isNotBlank()) {
                onCompletedTurnSynced(isUser, entry.text)
            }
        }
    }

    private fun computePcm16Rms(bytes: ByteArray): Float {
        if (bytes.size < 2) return 0f
        val shortBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        var sumSq = 0.0
        val count = shortBuffer.remaining()
        for (i in 0 until count) {
            val sample = shortBuffer.get(i).toDouble() / 32768.0
            sumSq += sample * sample
        }
        val rms = sqrt(sumSq / count)
        return (rms * 4.5).toFloat().coerceIn(0f, 1f)
    }

    private class ReconnectRequestedException(message: String) : Exception(message)
}
