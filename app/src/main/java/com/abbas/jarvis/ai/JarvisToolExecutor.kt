package com.abbas.jarvis.ai

import com.abbas.jarvis.data.ActionOrigin
import com.abbas.jarvis.data.JarvisStore
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.domain.ConfirmationGate
import com.abbas.jarvis.domain.TaskPlannerLogic
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Executes non-sensitive local tools (tasks, summaries, safe memory) and ALWAYS routes
 * sensitive actions (payments, messages, deletes, etc.) through ConfirmationGate.
 */
class JarvisToolExecutor(
    private val store: JarvisStore,
    private val confirmationGate: ConfirmationGate,
    private val onTaskChanged: suspend (TaskItem) -> Unit,
    private val onActionProposed: (String) -> Unit
) {

    suspend fun execute(
        name: String,
        args: Map<String, kotlinx.serialization.json.JsonElement>,
        origin: ActionOrigin
    ): JsonObject {
        return when (name) {
            ToolSchemas.ADD_TASK -> {
                val title = args["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (title.isBlank()) {
                    return errorJson("Task title is required.")
                }
                val dueMillis = TaskPlannerLogic.parseFlexibleIsoDateTime(
                    args["due_time_iso"]?.jsonPrimitive?.contentOrNull
                )
                val reminder = (args["reminder_enabled"]?.jsonPrimitive?.booleanOrNull ?: (dueMillis != null)) && dueMillis != null
                val task = TaskItem(
                    title = title,
                    notes = args["notes"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    dueAtMillis = dueMillis,
                    priority = TaskPlannerLogic.parsePriority(args["priority"]?.jsonPrimitive?.contentOrNull),
                    category = TaskPlannerLogic.parseCategory(args["category"]?.jsonPrimitive?.contentOrNull),
                    reminderEnabled = reminder
                )
                store.addTask(task)
                onTaskChanged(task)
                JsonObject(
                    mapOf(
                        "success" to JsonPrimitive(true),
                        "task_id" to JsonPrimitive(task.id),
                        "title" to JsonPrimitive(task.title),
                        "priority" to JsonPrimitive(task.priority.label),
                        "reminder_scheduled" to JsonPrimitive(task.reminderEnabled)
                    )
                )
            }

            ToolSchemas.LIST_TASKS -> {
                val filter = args["filter"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.ENGLISH) ?: "today"
                val all = store.tasksFlow.first()
                val filtered = when (filter) {
                    "completed" -> all.filter { it.completed }
                    "pending" -> all.filter { !it.completed }.sortedBy { it.priority.sortOrder }
                    "all" -> all
                    else -> TaskPlannerLogic.tasksForToday(all)
                }
                val fmt = SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH)
                val arr = JsonArray(
                    filtered.take(20).map { task ->
                        JsonObject(
                            mapOf(
                                "id" to JsonPrimitive(task.id),
                                "title" to JsonPrimitive(task.title),
                                "priority" to JsonPrimitive(task.priority.label),
                                "category" to JsonPrimitive(task.category.label),
                                "completed" to JsonPrimitive(task.completed),
                                "due" to JsonPrimitive(task.dueAtMillis?.let { fmt.format(Date(it)) } ?: "none")
                            )
                        )
                    }
                )
                JsonObject(
                    mapOf(
                        "count" to JsonPrimitive(filtered.size),
                        "tasks" to arr
                    )
                )
            }

            ToolSchemas.COMPLETE_TASK -> {
                val target = findTask(args["task_id_or_title"]?.jsonPrimitive?.contentOrNull)
                    ?: return errorJson("Task not found.")
                val updated = store.updateTask(target.id) { it.copy(completed = true) }
                if (updated != null) onTaskChanged(updated)
                JsonObject(
                    mapOf(
                        "success" to JsonPrimitive(true),
                        "task_id" to JsonPrimitive(target.id),
                        "title" to JsonPrimitive(target.title)
                    )
                )
            }

            ToolSchemas.RESCHEDULE_TASK -> {
                val target = findTask(args["task_id_or_title"]?.jsonPrimitive?.contentOrNull)
                    ?: return errorJson("Task not found.")
                val newDue = TaskPlannerLogic.parseFlexibleIsoDateTime(
                    args["new_due_time_iso"]?.jsonPrimitive?.contentOrNull
                ) ?: return errorJson("Could not parse new_due_time_iso. Use format like '2027-01-02T17:00' or '17:00'.")
                val updated = store.updateTask(target.id) { it.copy(dueAtMillis = newDue, reminderEnabled = true) }
                if (updated != null) onTaskChanged(updated)
                JsonObject(
                    mapOf(
                        "success" to JsonPrimitive(true),
                        "task_id" to JsonPrimitive(target.id),
                        "title" to JsonPrimitive(target.title),
                        "reminder_updated" to JsonPrimitive(true)
                    )
                )
            }

            ToolSchemas.DELETE_TASK_REQUEST -> {
                val target = findTask(args["task_id_or_title"]?.jsonPrimitive?.contentOrNull)
                    ?: return errorJson("Task not found.")
                val pending = confirmationGate.proposeFromTool(
                    actionTypeRaw = "DELETE_TASK",
                    title = "Delete task: ${target.title}",
                    what = "Permanently delete task '${target.title}' from your planner",
                    recipient = "Jarvis Local Planner",
                    amount = "Not applicable",
                    risk = "This task and its reminder will be removed.",
                    origin = origin,
                    targetTaskId = target.id
                )
                onActionProposed(pending.id)
                JsonObject(
                    mapOf(
                        "status" to JsonPrimitive("awaiting_on_screen_confirmation"),
                        "action_id" to JsonPrimitive(pending.id),
                        "message" to JsonPrimitive("A Confirm button is now visible on Abbas's screen. Do NOT assume it is deleted until he taps Confirm.")
                    )
                )
            }

            ToolSchemas.REMEMBER_PREFERENCE -> {
                val fact = args["fact"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (fact.isBlank()) return errorJson("Nothing provided to remember.")
                val saved = store.addMemory(fact)
                saved.fold(
                    onSuccess = { item ->
                        JsonObject(
                            mapOf(
                                "success" to JsonPrimitive(true),
                                "memory_id" to JsonPrimitive(item.id),
                                "content" to JsonPrimitive(item.content)
                            )
                        )
                    },
                    onFailure = { err ->
                        JsonObject(
                            mapOf(
                                "success" to JsonPrimitive(false),
                                "blocked_reason" to JsonPrimitive(err.message ?: "Secret blocked by policy.")
                            )
                        )
                    }
                )
            }

            ToolSchemas.FORGET_PREFERENCE -> {
                val query = args["query"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val removed = store.forgetMatchingMemory(query)
                JsonObject(
                    mapOf(
                        "success" to JsonPrimitive(true),
                        "deleted_count" to JsonPrimitive(removed)
                    )
                )
            }

            ToolSchemas.GET_DAILY_SUMMARY -> {
                val mode = args["mode"]?.jsonPrimitive?.contentOrNull ?: "day_plan"
                val tasks = store.tasksFlow.first()
                JsonObject(
                    mapOf(
                        "mode" to JsonPrimitive(mode),
                        "summary" to JsonPrimitive(TaskPlannerLogic.buildSummary(mode, tasks))
                    )
                )
            }

            ToolSchemas.REQUEST_CONFIRMATION -> {
                val pending = confirmationGate.proposeFromTool(
                    actionTypeRaw = args["action_type"]?.jsonPrimitive?.contentOrNull,
                    title = args["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    what = args["what"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    recipient = args["recipient"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    amount = args["amount"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    risk = args["risk"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    origin = origin
                )
                onActionProposed(pending.id)
                val voiceNote = if (origin == ActionOrigin.VOICE_TOOL) {
                    " Voice alone is NOT enough. Tell Abbas to tap the Confirm button on screen."
                } else {
                    " Ask Abbas to review the details and tap Confirm on screen."
                }
                JsonObject(
                    mapOf(
                        "status" to JsonPrimitive("awaiting_on_screen_confirmation"),
                        "action_id" to JsonPrimitive(pending.id),
                        "message" to JsonPrimitive("Confirmation card displayed.$voiceNote")
                    )
                )
            }

            else -> errorJson("Unknown tool: $name")
        }
    }

    private suspend fun findTask(query: String?): TaskItem? {
        val q = query?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
        if (q.isEmpty()) return null
        val tasks = store.tasksFlow.first()
        return tasks.firstOrNull { it.id.equals(q, ignoreCase = true) }
            ?: tasks.firstOrNull { it.title.lowercase(Locale.ENGLISH).contains(q) }
    }

    private fun errorJson(message: String): JsonObject = JsonObject(
        mapOf(
            "success" to JsonPrimitive(false),
            "error" to JsonPrimitive(message)
        )
    )
}
