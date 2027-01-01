package es.brujula.jitai.core.data

import es.brujula.jitai.core.model.EmaCheckIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Adherencia al registro diario: días con al menos un registro entre los días que han pasado.
 * Varios registros en un día cuentan una vez; no hay rachas ni nada que perder.
 */
object Adherence {

    /** Objetivo exploratorio del programa piloto. Orienta la revisión; no puntúa a nadie. */
    const val EXPLORATORY_TARGET_PERCENT = 70

    data class SinceStart(val daysWithCheckIn: Int, val daysElapsed: Int) {
        val percent: Int get() = ratio(daysWithCheckIn, daysElapsed)
        val reachesTarget: Boolean get() = percent >= EXPLORATORY_TARGET_PERCENT
    }

    fun last7DaysPercent(checkIns: List<EmaCheckIn>, today: LocalDate, zoneId: ZoneId): Int {
        val from = today.minusDays(6)
        return ratio(daysWithCheckIn(checkIns, zoneId).count { it in from..today }, 7)
    }

    /** Desde el primer registro hasta hoy, ambos incluidos. Nulo si no hay registros. */
    fun sinceStart(checkIns: List<EmaCheckIn>, today: LocalDate, zoneId: ZoneId): SinceStart? {
        val days = daysWithCheckIn(checkIns, zoneId).filter { it <= today }
        val first = days.minOrNull() ?: return null
        return SinceStart(
            daysWithCheckIn = days.size,
            daysElapsed = (ChronoUnit.DAYS.between(first, today) + 1).toInt()
        )
    }

    private fun daysWithCheckIn(checkIns: List<EmaCheckIn>, zoneId: ZoneId): Set<LocalDate> =
        checkIns.mapTo(mutableSetOf()) {
            Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate()
        }

    private fun ratio(part: Int, total: Int): Int =
        if (total <= 0) 0 else (part * 100f / total).roundToInt().coerceIn(0, 100)
}
