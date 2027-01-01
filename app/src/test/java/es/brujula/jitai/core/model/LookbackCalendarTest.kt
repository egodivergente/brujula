package es.brujula.jitai.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class LookbackCalendarTest {

    /** Cada día de una semana entera como último día, y los dos cambios de año y de febrero. */
    private val lastDays = List(7) { LocalDate.of(2026, 12, 21).plusDays(it.toLong()) } +
        LocalDate.of(2027, 1, 3) + LocalDate.of(2028, 3, 1)

    @Test
    fun `son treinta dias seguidos y el ultimo entra`() {
        lastDays.forEach { last ->
            val days = LookbackCalendar.weeks(last).flatten().filterNotNull()
            assertEquals(30, days.size)
            assertEquals(LookbackCalendar.firstDay(last), days.first())
            assertEquals(last, days.last())
            days.zipWithNext().forEach { (a, b) -> assertEquals(a.plusDays(1), b) }
        }
    }

    @Test
    fun `cada fila va de lunes a domingo`() {
        lastDays.forEach { last ->
            LookbackCalendar.weeks(last).forEach { week ->
                assertEquals(7, week.size)
                assertTrue("fila vacía acabando en $last", week.any { it != null })
                week.forEachIndexed { index, day ->
                    if (day != null) assertEquals(DayOfWeek.of(index + 1), day.dayOfWeek)
                }
            }
        }
    }

    @Test
    fun `el maximo que se puede guardar son los dias del calendario`() {
        assertEquals(LookbackCalendar.DAYS, MilestoneCounts.DAYS_RANGE.last)
    }
}
