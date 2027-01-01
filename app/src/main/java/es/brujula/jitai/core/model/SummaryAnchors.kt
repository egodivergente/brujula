package es.brujula.jitai.core.model

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Hasta dónde llegaban los dos últimos resúmenes compartidos. El siguiente cuenta desde ahí
 * lo que ha pasado, para que la consulta no tenga que deducirlo de medias acumuladas.
 */
@Serializable
data class SummaryAnchors(val lastMillis: Long = 0L, val previousMillis: Long = 0L) {

    /** Compartir dos veces el mismo día es la misma consulta: no acorta el periodo. */
    fun shared(cutMillis: Long, zoneId: ZoneId): SummaryAnchors = when {
        lastMillis <= 0L -> SummaryAnchors(cutMillis)
        dayOf(lastMillis, zoneId) == dayOf(cutMillis, zoneId) -> SummaryAnchors(cutMillis, previousMillis)
        else -> SummaryAnchors(cutMillis, lastMillis)
    }

    /** Desde cuándo cuenta un resumen hecho ahora, o nulo si no se compartió otro un día anterior. */
    fun periodStart(nowMillis: Long, zoneId: ZoneId): Long? {
        val today = dayOf(nowMillis, zoneId)
        return listOf(lastMillis, previousMillis).firstOrNull { it > 0L && dayOf(it, zoneId) < today }
    }

    private fun dayOf(millis: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
}
