package com.abbas.jarvis.ai

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool

/**
 * Shared Gemini function declarations for both text chat (gemini-3.8-flash)
 * and Live Voice Mode (gemini-4-live).
 */
object ToolSchemas {

    const val ADD_TASK = "add_task"
    const val LIST_TASKS = "list_tasks"
    const val COMPLETE_TASK = "complete_task"
    const val RESCHEDULE_TASK = "reschedule_task"
    const val DELETE_TASK_REQUEST = "delete_task_request"
    const val REMEMBER_PREFERENCE = "remember_preference"
    const val FORGET_PREFERENCE = "forget_preference"
    const val GET_DAILY_SUMMARY = "get_daily_summary"
    const val REQUEST_CONFIRMATION = "request_sensitive_action_confirmation"

    private val addTaskDecl = FunctionDeclaration(
        name = ADD_TASK,
        description = "Add a new task or reminder to Abbas's local daily planner.",
        parameters = mapOf(
            "title" to Schema.string("Short task title in the language Abbas used"),
            "due_time_iso" to Schema.string("Optional due date/time like '2027-01-02T09:30' or '18:00'"),
            "priority" to Schema.string("One of HIGH, MEDIUM, LOW"),
            "category" to Schema.string("One of WORK, PERSONAL, ERRAND, HEALTH, LEARNING"),
            "reminder_enabled" to Schema.boolean("True if Abbas wants a notification reminder"),
            "notes" to Schema.string("Optional short notes")
        ),
        optionalParameters = listOf("due_time_iso", "priority", "category", "reminder_enabled", "notes")
    )

    private val listTasksDecl = FunctionDeclaration(
        name = LIST_TASKS,
        description = "List Abbas's real saved tasks from the local planner.",
        parameters = mapOf(
            "filter" to Schema.string("One of today, pending, completed, all")
        ),
        optionalParameters = listOf("filter")
    )

    private val completeTaskDecl = FunctionDeclaration(
        name = COMPLETE_TASK,
        description = "Mark an existing task as completed.",
        parameters = mapOf(
            "task_id_or_title" to Schema.string("Task ID or matching part of the title")
        )
    )

    private val rescheduleTaskDecl = FunctionDeclaration(
        name = RESCHEDULE_TASK,
        description = "Reschedule an existing task to a new date/time.",
        parameters = mapOf(
            "task_id_or_title" to Schema.string("Task ID or matching part of the title"),
            "new_due_time_iso" to Schema.string("New date/time like '2027-01-02T17:00' or '17:00'")
        )
    )

    private val deleteTaskRequestDecl = FunctionDeclaration(
        name = DELETE_TASK_REQUEST,
        description = "Request deletion of a task. Always triggers an on-screen Confirm button before deleting.",
        parameters = mapOf(
            "task_id_or_title" to Schema.string("Task ID or matching part of the title")
        )
    )

    private val rememberPreferenceDecl = FunctionDeclaration(
        name = REMEMBER_PREFERENCE,
        description = "Remember a non-secret routine, preference, or fact for Abbas. NEVER pass OTP, PIN, password, card, or bank numbers.",
        parameters = mapOf(
            "fact" to Schema.string("The non-secret preference or routine to remember")
        )
    )

    private val forgetPreferenceDecl = FunctionDeclaration(
        name = FORGET_PREFERENCE,
        description = "Forget/delete remembered notes matching a query when Abbas says 'forget this'.",
        parameters = mapOf(
            "query" to Schema.string("Word or phrase identifying what to forget")
        )
    )

    private val getDailySummaryDecl = FunctionDeclaration(
        name = GET_DAILY_SUMMARY,
        description = "Get a structured morning, night, or day-plan summary of Abbas's real saved tasks.",
        parameters = mapOf(
            "mode" to Schema.string("One of morning, night, day_plan")
        )
    )

    private val requestConfirmationDecl = FunctionDeclaration(
        name = REQUEST_CONFIRMATION,
        description = "MANDATORY gate before ANY sensitive action (payment, purchase, subscription, transfer, bank account, private messages/photos/contacts/health/family, sending/posting as Abbas, deleting/modifying files, installing apps). Shows an on-screen Confirm button. Voice alone is never enough.",
        parameters = mapOf(
            "action_type" to Schema.string("PAYMENT, BANK, PERSONAL_DATA, SEND_OR_POST, DELETE_OR_MODIFY, INSTALL_APP, or OTHER"),
            "title" to Schema.string("Short action title"),
            "what" to Schema.string("Exact action Jarvis would take"),
            "recipient" to Schema.string("Who receives it or which app/file is affected"),
            "amount" to Schema.string("Exact amount with currency, or 'Not applicable'"),
            "risk" to Schema.string("Clear risk explanation before Abbas decides")
        )
    )

    val allTools: List<Tool> = listOf(
        Tool.functionDeclarations(
            listOf(
                addTaskDecl,
                listTasksDecl,
                completeTaskDecl,
                rescheduleTaskDecl,
                deleteTaskRequestDecl,
                rememberPreferenceDecl,
                forgetPreferenceDecl,
                getDailySummaryDecl,
                requestConfirmationDecl
            )
        )
    )
}
