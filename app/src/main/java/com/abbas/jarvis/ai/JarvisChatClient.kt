package com.abbas.jarvis.ai

import com.abbas.jarvis.data.ActionOrigin
import com.abbas.jarvis.data.ChatMessage
import com.abbas.jarvis.data.MemoryItem
import com.abbas.jarvis.data.MessageRole
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.domain.JarvisPrompt
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig

/**
 * Text chat client powered by Gemini (gemini-3.8-flash) via Firebase AI Logic with App Check.
 * Runs a bounded function-calling loop using the shared JarvisToolExecutor.
 */
class JarvisChatClient(
    private val toolExecutor: JarvisToolExecutor
) {
    companion object {
        const val TEXT_MODEL_NAME = "gemini-3.8-flash"
        private const val MAX_TOOL_HOPS = 4
    }

    suspend fun sendMessage(
        userText: String,
        history: List<ChatMessage>,
        tasks: List<TaskItem>,
        memories: List<MemoryItem>
    ): Result<String> {
        if (!FirebaseStatus.isConfigured) {
            return Result.failure(
                IllegalStateException(
                    "Firebase is not configured yet. Add your real google-services.json in app/ and enable Firebase AI Logic + App Check."
                )
            )
        }

        return try {
            val systemText = JarvisPrompt.buildRuntimeSystemInstruction(tasks = tasks, memories = memories)
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = TEXT_MODEL_NAME,
                generationConfig = generationConfig {
                    temperature = 0.6f
                    maxOutputTokens = 800
                },
                systemInstruction = content { text(systemText) },
                tools = ToolSchemas.allTools
            )

            // Convert recent persisted messages into chat history (exclude system/warning notices).
            val priorHistory: List<Content> = history
                .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
                .takeLast(20)
                .map { msg ->
                    content(role = if (msg.role == MessageRole.USER) "user" else "model") {
                        text(msg.text)
                    }
                }

            val chat = model.startChat(history = priorHistory)
            var response = chat.sendMessage(userText)
            var hops = 0

            while (response.functionCalls.isNotEmpty() && hops < MAX_TOOL_HOPS) {
                hops++
                val responseParts = response.functionCalls.map { call ->
                    val resultJson = toolExecutor.execute(
                        name = call.name,
                        args = call.args,
                        origin = ActionOrigin.TEXT_TOOL
                    )
                    FunctionResponsePart(call.name, resultJson, call.id)
                }
                val functionResponseContent = content(role = "function") {
                    responseParts.forEach { part(it) }
                }
                response = chat.sendMessage(functionResponseContent)
            }

            val reply = response.text?.trim().orEmpty()
            if (reply.isBlank()) {
                Result.success("Done, Abbas.")
            } else {
                Result.success(reply)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
