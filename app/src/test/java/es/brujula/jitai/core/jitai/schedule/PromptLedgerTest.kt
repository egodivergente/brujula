package es.brujula.jitai.core.jitai.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptLedgerTest {

    private val today = 20_812L

    @Test
    fun `una franja avisa una sola vez al dia`() {
        val first = PromptLedger.claimWindow(PromptLedgerState(), planItemId = 7, timeLabel = "21:30", todayEpochDay = today)
        val second = PromptLedger.claimWindow(first.state, planItemId = 7, timeLabel = "21:30", todayEpochDay = today)

        assertTrue(first.granted)
        assertFalse(second.granted)
        assertEquals(first.state, second.state)
    }

    @Test
    fun `al dia siguiente la misma franja vuelve a poder avisar`() {
        val first = PromptLedger.claimWindow(PromptLedgerState(), 7, "21:30", today)
        val nextDay = PromptLedger.claimWindow(first.state, 7, "21:30", today + 1)

        assertTrue(nextDay.granted)
        assertEquals(today + 1, nextDay.state.epochDay)
        assertEquals(setOf("7@21:30"), nextDay.state.windowKeys)
    }

    @Test
    fun `cada franja lleva su cuenta`() {
        val first = PromptLedger.claimWindow(PromptLedgerState(), 7, "21:30", today)
        val other = PromptLedger.claimWindow(first.state, 8, "21:30", today)

        assertTrue(other.granted)
        assertEquals(setOf("7@21:30", "8@21:30"), other.state.windowKeys)
    }

    @Test
    fun `si la persona cambia la hora es un aviso distinto`() {
        val first = PromptLedger.claimWindow(PromptLedgerState(), 7, "17:30", today)
        val moved = PromptLedger.claimWindow(first.state, 7, "22:00", today)

        assertTrue(moved.granted)
    }

    @Test
    fun `la misma hora escrita de otra forma no cuenta como cambio`() {
        val first = PromptLedger.claimWindow(PromptLedgerState(), 7, "21:30", today)
        val sameTime = PromptLedger.claimWindow(first.state, 7, " 21.30 ", today)

        assertFalse(sameTime.granted)
    }

    @Test
    fun `consultar una franja no la gasta`() {
        assertFalse(PromptLedger.isWindowClaimed(PromptLedgerState(), 7, "21:30", today))

        val claimed = PromptLedger.claimWindow(PromptLedgerState(), 7, "21:30", today).state
        assertTrue(PromptLedger.isWindowClaimed(claimed, 7, "21.30", today))
        assertFalse(PromptLedger.isWindowClaimed(claimed, 7, "21:30", today + 1))
    }

    @Test
    fun `cada reevaluacion se anuncia una sola vez`() {
        val first = PromptLedger.claimReevaluation(PromptLedgerState(), dueAtMillis = 1_000L)
        val again = PromptLedger.claimReevaluation(first.state, dueAtMillis = 1_000L)
        val newer = PromptLedger.claimReevaluation(again.state, dueAtMillis = 2_000L)

        assertTrue(first.granted)
        assertFalse(again.granted)
        assertTrue(newer.granted)
        assertEquals(2_000L, newer.state.announcedReevalDueAtMillis)
    }

    @Test
    fun `sin reevaluacion pendiente no hay nada que anunciar`() {
        assertFalse(PromptLedger.claimReevaluation(PromptLedgerState(), dueAtMillis = 0L).granted)
    }

    @Test
    fun `el cambio de dia no borra la reevaluacion ya anunciada`() {
        val announced = PromptLedger.claimReevaluation(PromptLedgerState(), 1_000L).state
        val nextDay = PromptLedger.claimWindow(announced, 7, "09:00", today + 1).state

        assertFalse(PromptLedger.claimReevaluation(nextDay, 1_000L).granted)
    }
}
