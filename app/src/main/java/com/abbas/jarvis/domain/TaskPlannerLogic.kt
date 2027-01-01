package com.abbas.jarvis.domain

import com.abbas.jarvis.data.TaskCategory
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.data.TaskPriority
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pure Kotlin planning & summary helpers shared across UI, Gemini tool calls, and unit tests.
 */
object TaskPlannerLogic {

    fun topPriorities(tasks: List<TaskItem>, limit: Int = 3): List<TaskItem> {
        return tasks
            .filter { !it.completed }
            .sortedWith(
                compareBy<TaskItem>(
                    { it.priority.sortOrder },
                    { it.dueAtMillis ?: Long.MAX_VALUE },
                    { it.createdAtMillis }
                )
            )
            .take(limit)
    }

    fun isSameDay(millisA: Long, millisB: Long): Boolean {
        val calA = Calendar.getInstance().apply { timeInMillis = millisA }
        val calB = Calendar.getInstance().apply { timeInMillis = millisB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun tasksForToday(tasks: List<TaskItem>, nowMillis: Long = System.currentTimeMillis()): List<TaskItem> {
        return tasks
            .filter { !it.completed && (it.dueAtMillis == null || isSameDay(it.dueAtMillis, nowMillis) || it.dueAtMillis < nowMillis) }
            .sortedWith(
                compareBy<TaskItem>(
                    { it.priority.sortOrder },
                    { it.dueAtMillis ?: Long.MAX_VALUE }
                )
            )
    }

    fun upcomingTasks(tasks: List<TaskItem>, nowMillis: Long = System.currentTimeMillis()): List<TaskItem> {
        return tasks
            .filter { !it.completed && it.dueAtMillis != null && it.dueAtMillis > nowMillis && !isSameDay(it.dueAtMillis, nowMillis) }
            .sortedBy { it.dueAtMillis }
    }

    fun parseFlexibleIsoDateTime(raw: String?, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd",
            "HH:mm"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
                val parsed = sdf.parse(trimmed) ?: continue
                return if (pattern == "HH:mm") {
                    val timeCal = Calendar.getInstance().apply { time = parsed }
                    Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        set(Calendar.HOUR_OF_DAY, timeCal.get(Calendar.HOUR_OF_DAY))
                        set(Calendar.MINUTE, timeCal.get(Calendar.MINUTE))
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        if (timeInMillis <= nowMillis) {
                            add(Calendar.DAY_OF_YEAR, 1)
                        }
                    }.timeInMillis
                } else {
                    parsed.time
                }
            } catch (_: Exception) {
                // Try next format
            }
        }
        return null
    }

    fun buildSummary(
        mode: String,
        tasks: List<TaskItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).format(Date(nowMillis))
        val timeFmt = SimpleDateFormat("h:mm a", Locale.ENGLISH)
        val pending = tasks.filter { !it.completed }.sortedBy { it.priority.sortOrder }
        val completed = tasks.filter { it.completed }
        val top3 = topPriorities(tasks, 3)

        return when (mode.lowercase(Locale.ENGLISH)) {
            "morning" -> buildString {
                append("Date: $dateStr\n")
                append("Weather: Not connected in Version 1 (check Weather app manually).\n")
                append("Pending tasks: ${pending.size}\n")
                if (top3.isEmpty()) {
                    append("Top 3 priorities: None saved yet.")
                } else {
                    append("Top 3 priorities:\n")
                    top3.forEachIndexed { idx, task ->
                        val due = task.dueAtMillis?.let { " at ${timeFmt.format(Date(it))}" } ?: ""
                        append("${idx + 1}. ${task.title} (${task.priority.label})$due\n")
                    }
                }
            }.trim()

            "night" -> buildString {
                append("Completed today: ${completed.size}\n")
                completed.take(10).forEach { append("✓ ${it.title}\n") }
                append("\nMoving to tomorrow: ${pending.size}\n")
                pending.take(10).forEach { append("• ${it.title} (${it.priority.label})\n") }
            }.trim()

            else -> buildString {
                append("Pending tasks for $dateStr: ${pending.size}\n")
                if (pending.isEmpty()) {
                    append("No pending tasks saved yet. Ask Abbas how many free hours he has before proposing a plan.")
                } else {
                    pending.take(12).forEach { task ->
                        val due = task.dueAtMillis?.let { " · ${timeFmt.format(Date(it))}" } ?: ""
                        append("• [${task.priority.label}] ${task.title}$due\n")
                    }
                }
            }.trim()
        }
    }

    fun parsePriority(raw: String?): TaskPriority = when (raw?.trim()?.uppercase(Locale.ENGLISH)) {
        "HIGH", "URGENT", "P1" -> TaskPriority.HIGH
        "LOW", "P3" -> TaskPriority.LOW
        else -> TaskPriority.MEDIUM
    }

    fun parseCategory(raw: String?): TaskCategory = when (raw?.trim()?.uppercase(Locale.ENGLISH)) {
        "WORK" -> TaskCategory.WORK
        "ERRAND" -> TaskCategory.ERRAND
        "HEALTH" -> TaskCategory.HEALTH
        "LEARNING", "STUDY" -> TaskCategory.LEARNING
        else -> TaskCategory.PERSONAL
    }
}
