package es.brujula.jitai.core.data

import es.brujula.jitai.core.model.EmaCheckIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class AdherenceTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val today = LocalDate.of(2026, 12, 25)

    private fun checkInAt(local: LocalDateTime) = EmaCheckIn(
        timestampMillis = local.atZone(madrid).toInstant().toEpochMilli(),
        mood = 5,
        craving = 5,
        sexualDesire = 5,
        perceivedControl = 5,
        availableForSupport = true,
        isDriving = false
    )

    private fun daysAgo(vararg days: Long) =
        days.map { checkInAt(today.minusDays(it).atTime(20, 0)) }

    @Test
    fun `varios registros en un dia cuentan una vez`() {
        val checkIns = daysAgo(0, 0, 0)

        assertEquals(14, Adherence.last7DaysPercent(checkIns, today, madrid))
        assertEquals(Adherence.SinceStart(1, 1), Adherence.sinceStart(checkIns, today, madrid))
    }

    @Test
    fun `los ultimos siete dias incluyen hoy y no el octavo`() {
        assertEquals(100, Adherence.last7DaysPercent(daysAgo(0, 1, 2, 3, 4, 5, 6), today, madrid))
        assertEquals(0, Adherence.last7DaysPercent(daysAgo(7), today, madrid))
    }

    @Test
    fun `desde el primer registro cuenta tambien los dias en blanco`() {
        val since = requireNotNull(Adherence.sinceStart(daysAgo(9, 5, 0), today, madrid))

        assertEquals(Adherence.SinceStart(daysWithCheckIn = 3, daysElapsed = 10), since)
        assertEquals(30, since.percent)
        assertFalse(since.reachesTarget)
    }

    @Test
    fun `el objetivo se alcanza justo en el setenta por ciento`() {
        assertTrue(Adherence.SinceStart(7, 10).reachesTarget)
        assertFalse(Adherence.SinceStart(69, 100).reachesTarget)
    }

    @Test
    fun `sin registros no hay adherencia que ensenar`() {
        assertNull(Adherence.sinceStart(emptyList(), today, madrid))
        assertEquals(0, Adherence.last7DaysPercent(emptyList(), today, madrid))
    }

    @Test
    fun `el dia es el del telefono y no el de utc`() {
        val afterMidnight = listOf(checkInAt(today.atTime(0, 20)))

        assertEquals(Adherence.SinceStart(1, 1), Adherence.sinceStart(afterMidnight, today, madrid))
    }

    @Test
    fun `un registro fechado en el futuro no altera la cuenta`() {
        val checkIns = daysAgo(1, 0) + checkInAt(today.plusDays(3).atTime(9, 0))

        assertEquals(Adherence.SinceStart(2, 2), Adherence.sinceStart(checkIns, today, madrid))
    }
}
