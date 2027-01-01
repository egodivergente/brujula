package es.brujula.jitai.core.jitai.schedule

import es.brujula.jitai.core.model.DayTimeBlock
import java.time.LocalTime
import java.util.Locale

/**
 * Hora de un ancla de «Mi día». Se guarda como texto «HH:mm» (así no cambia el esquema de la
 * base de datos), pero aquí se lee como hora de verdad para poder programar el aviso.
 * Tolera lo que una persona escribe a mano: «9», «9:5», «21.30», «21h» o «21h30».
 */
object PlanTime {

    private val PATTERN = Regex("""^\s*(\d{1,2})\s*(?:[:.hH]\s*(\d{1,2}))?\s*[hH]?\s*$""")

    fun parse(label: String): LocalTime? {
        val match = PATTERN.matchEntire(label) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].ifEmpty { "0" }.toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }

    fun format(time: LocalTime): String =
        String.format(Locale.ROOT, "%02d:%02d", time.hour, time.minute)

    fun format(hour: Int, minute: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    /** Tramo del día al que pertenece una hora, para que la etiqueta acompañe a la hora elegida. */
    fun blockFor(time: LocalTime): DayTimeBlock = when (time.hour) {
        in 6..13 -> DayTimeBlock.MORNING
        in 14..20 -> DayTimeBlock.AFTERNOON
        in 21..23 -> DayTimeBlock.NIGHT
        else -> DayTimeBlock.LATE_NIGHT
    }

    /** Devuelve la hora en formato «HH:mm» o, si no se entiende, el texto de reserva. */
    fun normalize(label: String, fallback: String): String =
        parse(label)?.let(::format) ?: fallback
}
