package es.brujula.jitai.core.jitai.schedule

import es.brujula.jitai.core.model.DayTimeBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class PlanTimeTest {

    @Test
    fun `entiende las formas habituales de escribir una hora`() {
        assertEquals(LocalTime.of(9, 0), PlanTime.parse("9"))
        assertEquals(LocalTime.of(9, 5), PlanTime.parse("9:5"))
        assertEquals(LocalTime.of(21, 30), PlanTime.parse("21.30"))
        assertEquals(LocalTime.of(21, 0), PlanTime.parse("21h"))
        assertEquals(LocalTime.of(21, 30), PlanTime.parse("21h30"))
        assertEquals(LocalTime.of(21, 30), PlanTime.parse("21:30h"))
        assertEquals(LocalTime.of(7, 45), PlanTime.parse("  07:45 "))
        assertEquals(LocalTime.of(0, 0), PlanTime.parse("00:00"))
        assertEquals(LocalTime.of(23, 59), PlanTime.parse("23:59"))
    }

    @Test
    fun `lo que no es una hora no se inventa`() {
        listOf("", "   ", "tarde", "por la noche", "24:00", "12:60", "7pm", "-1", "1:2:3", "123").forEach {
            assertNull(it, PlanTime.parse(it))
        }
    }

    @Test
    fun `siempre escribe la hora con dos cifras`() {
        assertEquals("09:05", PlanTime.format(LocalTime.of(9, 5)))
        assertEquals("00:00", PlanTime.format(0, 0))
        assertEquals("23:59", PlanTime.format(99, 99))
    }

    @Test
    fun `normaliza lo que entiende y usa la reserva en lo que no`() {
        assertEquals("09:00", PlanTime.normalize("9", fallback = "22:00"))
        assertEquals("21:30", PlanTime.normalize("21h30", fallback = "22:00"))
        assertEquals("17:30", PlanTime.normalize("por la tarde", fallback = "17:30"))
    }

    @Test
    fun `cada hora cae en su tramo del dia`() {
        assertEquals(DayTimeBlock.MORNING, PlanTime.blockFor(LocalTime.of(6, 0)))
        assertEquals(DayTimeBlock.MORNING, PlanTime.blockFor(LocalTime.of(13, 59)))
        assertEquals(DayTimeBlock.AFTERNOON, PlanTime.blockFor(LocalTime.of(14, 0)))
        assertEquals(DayTimeBlock.AFTERNOON, PlanTime.blockFor(LocalTime.of(20, 59)))
        assertEquals(DayTimeBlock.NIGHT, PlanTime.blockFor(LocalTime.of(21, 0)))
        assertEquals(DayTimeBlock.NIGHT, PlanTime.blockFor(LocalTime.of(23, 59)))
        assertEquals(DayTimeBlock.LATE_NIGHT, PlanTime.blockFor(LocalTime.of(0, 0)))
        assertEquals(DayTimeBlock.LATE_NIGHT, PlanTime.blockFor(LocalTime.of(5, 59)))
    }

    @Test
    fun `la hora sugerida de cada tramo pertenece a ese tramo`() {
        DayTimeBlock.entries.forEach { block ->
            assertEquals(block, PlanTime.blockFor(PlanTime.parse(block.hoursHint)!!))
        }
    }
}
