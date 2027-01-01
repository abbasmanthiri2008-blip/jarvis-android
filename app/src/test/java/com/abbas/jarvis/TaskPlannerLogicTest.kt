package com.abbas.jarvis

import com.abbas.jarvis.data.TaskCategory
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.data.TaskPriority
import com.abbas.jarvis.domain.TaskPlannerLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskPlannerLogicTest {

    @Test
    fun topPrioritiesOrdersHighBeforeMediumAndLowAndSkipsCompleted() {
        val tasks = listOf(
            TaskItem(id = "1", title = "Read book", priority = TaskPriority.LOW),
            TaskItem(id = "2", title = "Already done", priority = TaskPriority.HIGH, completed = true),
            TaskItem(id = "3", title = "Pay rent reminder", priority = TaskPriority.HIGH),
            TaskItem(id = "4", title = "Team call", priority = TaskPriority.MEDIUM, category = TaskCategory.WORK),
            TaskItem(id = "5", title = "Gym", priority = TaskPriority.HIGH, category = TaskCategory.HEALTH)
        )

        val top3 = TaskPlannerLogic.topPriorities(tasks, 3)
        assertEquals(3, top3.size)
        assertEquals(listOf("3", "5", "4"), top3.map { it.id })
    }

    @Test
    fun parsesFlexibleDateAndTimeFormats() {
        assertNotNull(TaskPlannerLogic.parseFlexibleIsoDateTime("2027-01-02T09:30"))
        assertNotNull(TaskPlannerLogic.parseFlexibleIsoDateTime("2027-01-02 18:00"))
        assertNotNull(TaskPlannerLogic.parseFlexibleIsoDateTime("19:45"))
    }

    @Test
    fun morningAndNightSummariesReflectRealTasks() {
        val tasks = listOf(
            TaskItem(id = "a", title = "Submit project report", priority = TaskPriority.HIGH),
            TaskItem(id = "b", title = "Morning walk", priority = TaskPriority.LOW, completed = true)
        )

        val morning = TaskPlannerLogic.buildSummary("morning", tasks)
        assertTrue(morning.contains("Submit project report"))
        assertTrue(morning.contains("Weather: Not connected"))

        val night = TaskPlannerLogic.buildSummary("night", tasks)
        assertTrue(night.contains("Completed today: 1"))
        assertTrue(night.contains("Morning walk"))
        assertTrue(night.contains("Moving to tomorrow: 1"))
    }
}
