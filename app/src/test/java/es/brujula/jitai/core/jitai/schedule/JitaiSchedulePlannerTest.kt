package es.brujula.jitai.core.jitai.schedule

import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.DayTimeBlock
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class JitaiSchedulePlannerTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val settings = JitaiExperimentalSettings()

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(madrid).toInstant().toEpochMilli()

    private fun local(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(madrid).toLocalDateTime()

    private val noon = at(2026, 5, 12, 12)

    private fun anchor(
        id: Long,
        time: String,
        vulnerable: Boolean = true,
        completed: Boolean = false
    ) = DayPlanItem(
        id = id,
        title = "Ancla $id",
        timeBlock = DayTimeBlock.NIGHT,
        timeLabel = time,
        isVulnerableWindow = vulnerable,
        chosenAlternative = "Plan B",
        completed = completed
    )

    // --- Qué se programa ---------------------------------------------------------------------

    @Test
    fun `sin avisos no se programa nada`() {
        val triggers = JitaiSchedulePlanner.planTriggers(
            nowMillis = noon,
            settings = settings.copy(notificationsEnabled = false, reevalDueAtMillis = noon + 60_000L),
            dayPlan = listOf(anchor(1, "22:00")),
            zoneId = madrid
        )

        assertTrue(triggers.isEmpty())
    }

    @Test
    fun `la reevaluacion pendiente se programa a su hora exacta`() {
        val dueAt = noon + 20 * 60_000L
        val triggers = JitaiSchedulePlanner.planTriggers(noon, settings.copy(reevalDueAtMillis = dueAt), emptyList(), madrid)

        assertEquals(listOf(ScheduledTrigger(TriggerKind.REEVALUATION, dueAt)), triggers)
        assertEquals(JitaiSchedulePlanner.REEVALUATION_REQUEST_CODE, triggers.single().requestCode)
    }

    @Test
    fun `una reevaluacion ya vencida no se vuelve a programar`() {
        val triggers = JitaiSchedulePlanner.planTriggers(noon, settings.copy(reevalDueAtMillis = noon - 1), emptyList(), madrid)

        assertTrue(triggers.isEmpty())
    }

    @Test
    fun `solo las franjas marcadas como sensibles tienen aviso`() {
        val triggers = JitaiSchedulePlanner.planTriggers(
            noon,
            settings,
            listOf(anchor(1, "19:30", vulnerable = false), anchor(2, "22:00")),
            madrid
        )

        assertEquals(listOf(2L), triggers.map { it.planItemId })
        assertEquals(TriggerKind.VULNERABLE_WINDOW, triggers.single().kind)
    }

    @Test
    fun `una franja sin hora reconocible no se programa`() {
        val triggers = JitaiSchedulePlanner.planTriggers(noon, settings, listOf(anchor(1, "cuando pueda")), madrid)

        assertTrue(triggers.isEmpty())
    }

    @Test
    fun `los disparos salen ordenados por hora`() {
        val triggers = JitaiSchedulePlanner.planTriggers(
            noon,
            settings.copy(reevalDueAtMillis = noon + 20 * 60_000L),
            listOf(anchor(1, "23:00"), anchor(2, "01:30"), anchor(3, "18:00")),
            madrid
        )

        assertEquals(triggers.sortedBy { it.atMillis }, triggers)
        assertEquals(TriggerKind.REEVALUATION, triggers.first().kind)
        assertEquals(listOf(3L, 1L, 2L), triggers.drop(1).map { it.planItemId })
    }

    @Test
    fun `cada ancla tiene su propia alarma y ninguna pisa la de la reevaluacion`() {
        val codes = (1L..50L).map { JitaiSchedulePlanner.requestCodeForPlanItem(it) }

        assertEquals(codes.size, codes.toSet().size)
        assertFalse(codes.contains(JitaiSchedulePlanner.REEVALUATION_REQUEST_CODE))
        assertEquals(
            JitaiSchedulePlanner.requestCodeForPlanItem(7),
            ScheduledTrigger(TriggerKind.VULNERABLE_WINDOW, noon, planItemId = 7).requestCode
        )
    }

    // --- Cuándo ------------------------------------------------------------------------------

    @Test
    fun `una hora que aun no ha llegado es hoy`() {
        val next = JitaiSchedulePlanner.nextOccurrence(LocalTime.of(22, 0), noon, madrid)

        assertEquals(LocalDateTime.of(2026, 5, 12, 22, 0), local(next))
    }

    @Test
    fun `una hora ya pasada es manana`() {
        val next = JitaiSchedulePlanner.nextOccurrence(LocalTime.of(9, 0), noon, madrid)

        assertEquals(LocalDateTime.of(2026, 5, 13, 9, 0), local(next))
    }

    @Test
    fun `la hora exacta de ahora no vuelve a sonar hasta manana`() {
        val next = JitaiSchedulePlanner.nextOccurrence(LocalTime.of(12, 0), noon, madrid)

        assertEquals(LocalDateTime.of(2026, 5, 13, 12, 0), local(next))
    }

    @Test
    fun `lo ya hecho hoy no suena hoy`() {
        val pending = JitaiSchedulePlanner.planTriggers(noon, settings, listOf(anchor(1, "22:00")), madrid)
        val done = JitaiSchedulePlanner.planTriggers(noon, settings, listOf(anchor(1, "22:00", completed = true)), madrid)

        assertEquals(LocalDateTime.of(2026, 5, 12, 22, 0), local(pending.single().atMillis))
        assertEquals(LocalDateTime.of(2026, 5, 13, 22, 0), local(done.single().atMillis))
    }

    @Test
    fun `la madrugada de despues de medianoche pertenece al dia siguiente`() {
        val lateEvening = at(2026, 5, 12, 23, 30)
        val next = JitaiSchedulePlanner.nextOccurrence(LocalTime.of(1, 30), lateEvening, madrid)

        assertEquals(LocalDateTime.of(2026, 5, 13, 1, 30), local(next))
    }

    @Test
    fun `el cambio al horario de invierno no desplaza el aviso`() {
        // La noche del 24 al 25 de octubre de 2026 dura 25 horas en la península.
        val saturdayNight = at(2026, 10, 24, 22, 30)
        val next = JitaiSchedulePlanner.nextOccurrence(LocalTime.of(22, 0), saturdayNight, madrid)

        assertEquals(LocalDateTime.of(2026, 10, 25, 22, 0), local(next))
        assertNotEquals(saturdayNight + 23 * 3_600_000L + 30 * 60_000L, next)
    }

    @Test
    fun `una hora que no existe por el cambio de hora cae justo despues del salto`() {
        // El 29 de marzo de 2026 a las 02:00 pasan a ser las 03:00: las 02:30 no existen.
        val saturday = at(2026, 3, 28, 12)
        val next = JitaiSchedulePlanner.nextOccurrence(LocalTime.of(2, 30), saturday, madrid)

        assertEquals(LocalDateTime.of(2026, 3, 29, 3, 30), local(next))
        assertTrue(next > saturday)
    }

    // --- Horas de silencio -------------------------------------------------------------------

    @Test
    fun `el silencio nocturno cubre la madrugada`() {
        assertTrue(JitaiSchedulePlanner.fallsInQuietHours(LocalTime.of(23, 0), settings))
        assertTrue(JitaiSchedulePlanner.fallsInQuietHours(LocalTime.of(1, 30), settings))
        assertTrue(JitaiSchedulePlanner.fallsInQuietHours(LocalTime.of(7, 59), settings))
        assertFalse(JitaiSchedulePlanner.fallsInQuietHours(LocalTime.of(8, 0), settings))
        assertFalse(JitaiSchedulePlanner.fallsInQuietHours(LocalTime.of(22, 59), settings))
    }

    @Test
    fun `el silencio dentro del mismo dia y el silencio desactivado`() {
        val siesta = settings.copy(quietHoursStartHour = 13, quietHoursEndHour = 15)
        val none = settings.copy(quietHoursStartHour = 8, quietHoursEndHour = 8)

        assertTrue(JitaiSchedulePlanner.fallsInQuietHours(LocalTime.of(14, 0), siesta))
        assertFalse(JitaiSchedulePlanner.fallsInQuietHours(LocalTime.of(15, 0), siesta))
        assertFalse(JitaiSchedulePlanner.fallsInQuietHours(LocalTime.of(3, 0), none))
    }
}
