package com.abbas.jarvis

import com.abbas.jarvis.data.ActionOrigin
import com.abbas.jarvis.data.ConfirmationStatus
import com.abbas.jarvis.domain.ConfirmationGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfirmationGateTest {

    @Test
    fun oneConfirmTapCoversOneActionOnly() {
        val gate = ConfirmationGate()
        val first = gate.proposeFromTool(
            actionTypeRaw = "PAYMENT",
            title = "Pay electricity bill",
            what = "Pay current bill",
            recipient = "TANGEDCO",
            amount = "₹1,250",
            risk = "Money leaves your bank account immediately.",
            origin = ActionOrigin.VOICE_TOOL
        )
        val second = gate.proposeFromTool(
            actionTypeRaw = "DELETE_TASK",
            title = "Delete task",
            what = "Delete 'Gym'",
            recipient = "Local Planner",
            amount = "Not applicable",
            risk = "Task will be permanently removed.",
            origin = ActionOrigin.TEXT_TOOL
        )

        assertEquals(2, gate.pendingActions.value.size)

        val confirmed = gate.confirmByUiTap(first.id)
        assertNotNull(confirmed)
        assertEquals(ConfirmationStatus.CONFIRMED, confirmed?.status)
        // Second action must STILL remain pending!
        assertEquals(1, gate.pendingActions.value.size)
        assertEquals(second.id, gate.pendingActions.value.first().id)

        // Re-confirming the first action must return null (consumed once).
        assertNull(gate.confirmByUiTap(first.id))
    }

    @Test
    fun cancelMarksActionCancelledAndRemovesFromPending() {
        val gate = ConfirmationGate()
        val action = gate.proposeFromTool(
            actionTypeRaw = "SEND_MESSAGE",
            title = "Send WhatsApp",
            what = "Message Amma",
            recipient = "Amma",
            amount = "Not applicable",
            risk = "Sends message in your name.",
            origin = ActionOrigin.VOICE_TOOL
        )

        assertTrue(gate.hasPending())
        val cancelled = gate.cancel(action.id)
        assertEquals(ConfirmationStatus.CANCELLED, cancelled?.status)
        assertFalse(gate.hasPending())
    }
}
