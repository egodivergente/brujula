package es.brujula.jitai.core.model

import java.time.LocalDate

/**
 * Recuentos de los últimos 30 días que se anotan en los hitos. Lo que no es válido no se
 * guarda ni se ajusta: un número recortado parecería un dato de la persona.
 */
object MilestoneCounts {

    val DAYS_RANGE = 0..30

    /** Los episodios no llevan tope: puede haber más de uno al día. */
    fun areValid(days: Int, episodes: Int): Boolean = days in DAYS_RANGE && episodes >= 0
}

/** Los tres momentos en los que el programa se para a mirar atrás. */
object ProgramCheckpoints {

    val WEEKS = listOf(0, 6, 12)

    fun titleOf(week: Int): String = when (week) {
        0 -> "Punto de partida"
        6 -> "Mitad de camino"
        else -> "Mirada amplia"
    }
}

/**
 * Calendario retrospectivo de 30 días, el último incluido, en filas de lunes a domingo.
 * Ver los días ayuda a recordarlos mejor que pedir un número a secas.
 */
object LookbackCalendar {

    const val DAYS = 30

    fun firstDay(lastDay: LocalDate): LocalDate = lastDay.minusDays(DAYS - 1L)

    /** Las casillas nulas son los huecos antes del primer día y después del último. */
    fun weeks(lastDay: LocalDate): List<List<LocalDate?>> {
        val first = firstDay(lastDay)
        val leading = List<LocalDate?>(first.dayOfWeek.value - 1) { null }
        val days = List(DAYS) { first.plusDays(it.toLong()) }
        return (leading + days).chunked(7).map { week -> week + List(7 - week.size) { null } }
    }
}
