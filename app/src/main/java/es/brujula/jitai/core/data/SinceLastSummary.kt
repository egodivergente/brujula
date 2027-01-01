package es.brujula.jitai.core.data

import es.brujula.jitai.core.jitai.NoticeUtility
import es.brujula.jitai.core.jitai.ProximalOutcomes
import es.brujula.jitai.core.model.CopingSessionLog
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.SinceLastSummaryExport
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Lo que ha pasado desde el resumen anterior, contado sobre los registros y no restado. */
object SinceLastSummary {

    /** En la demostración todavía no se ha compartido nada: se enseña con dos semanas. */
    const val SHOWCASE_DAYS = 14L

    fun start(settings: JitaiExperimentalSettings, nowMillis: Long, zoneId: ZoneId): Long? =
        settings.summaryAnchors.periodStart(nowMillis, zoneId)
            ?: (nowMillis - SHOWCASE_DAYS * 86_400_000L).takeIf { settings.showcaseDataActive }

    fun build(
        fromMillis: Long,
        nowMillis: Long,
        zoneId: ZoneId,
        checkIns: List<EmaCheckIn>,
        copingSessions: List<CopingSessionLog>,
        notified: List<JitaiDecisionRecord>
    ): SinceLastSummaryExport {
        fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()

        val records = checkIns.filter { it.timestampMillis > fromMillis }
        // Las parejas se forman con todo: un momento intenso de antes puede revisarse después.
        val pairs = ProximalOutcomes.pairs(checkIns, copingSessions)
            .filter { it.followUp.timestampMillis > fromMillis }

        // Del día siguiente al resumen anterior hasta hoy. El del corte entra solo si hubo
        // registros después de compartir.
        val startDay = dayOf(fromMillis)
        val recordDays = records.map { dayOf(it.timestampMillis) }.toSet()
        val days = (ChronoUnit.DAYS.between(startDay, dayOf(nowMillis)) + if (startDay in recordDays) 1 else 0)
            .coerceAtLeast(1L)

        fun mean(values: List<Int>): Float? =
            if (values.isEmpty()) null else (values.average() * 10).roundToInt() / 10f

        return SinceLastSummaryExport(
            fromIso = Instant.ofEpochMilli(fromMillis).toString(),
            checkIns = records.size,
            daysWithCheckInPercent = (recordDays.size * 100f / days).roundToInt().coerceIn(0, 100),
            averageMood = mean(records.map { it.mood }),
            averageCraving = mean(records.map { it.craving }),
            averagePerceivedControl = mean(records.map { it.perceivedControl }),
            copingSessions = copingSessions.count { it.timestampMillis > fromMillis },
            proximalOutcome = ProximalOutcomes.summarizePairs(pairs).toExport(),
            noticeUtility = NoticeUtility.summarize(notified.filter { it.timestampMillis > fromMillis }).toExport()
        )
    }
}
