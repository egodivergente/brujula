package es.brujula.jitai.core.data

import es.brujula.jitai.core.jitai.NoticeUtilitySummary
import es.brujula.jitai.core.jitai.ProximalOutcomeSummary
import es.brujula.jitai.core.jitai.ProximalOutcomes
import es.brujula.jitai.core.model.AgreedClinicalSummaryExport
import es.brujula.jitai.core.model.CopingSessionLog
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.MilestoneReflection
import es.brujula.jitai.core.model.NoticeUtilityExport
import es.brujula.jitai.core.model.ProximalOutcomeExport
import es.brujula.jitai.core.model.SinceLastSummaryExport
import es.brujula.jitai.core.model.ToolOutcomeExport
import es.brujula.jitai.core.model.toExport
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * El resumen que la persona puede llevar a su enfermera. Se construye siempre igual, se
 * enseñe en pantalla, se comparta como texto o salga en FHIR: solo cifras agregadas, nunca
 * notas, nombres de zonas ni coordenadas.
 */
object AgreedSummary {

    const val PRIVACY_NOTICE =
        "Resumen voluntario generado en el dispositivo. Excluye coordenadas GPS, nombres de zonas y notas personales."

    private val prettyJson = Json { prettyPrint = true }

    fun build(
        settings: JitaiExperimentalSettings,
        checkIns: List<EmaCheckIn>,
        zonesCount: Int,
        copingSessions: List<CopingSessionLog>,
        milestones: List<MilestoneReflection>,
        adherenceLast7DaysPercent: Int,
        generatedAtIso: String,
        adherenceSinceStart: Adherence.SinceStart? = null,
        noticeUtility: NoticeUtilitySummary = NoticeUtilitySummary.EMPTY,
        sinceLastSummary: SinceLastSummaryExport? = null
    ): AgreedClinicalSummaryExport {
        val proximal = ProximalOutcomes.summarize(checkIns, copingSessions)
        return AgreedClinicalSummaryExport(
            generatedAtIso = generatedAtIso,
            privacyNotice = PRIVACY_NOTICE,
            programWeek = settings.currentProgramWeek,
            goal = settings.programGoal.title,
            totalCheckInsCompleted = checkIns.size,
            last7DaysAdherencePercent = adherenceLast7DaysPercent,
            averageMood = mean(checkIns.map { it.mood }),
            averageCraving = mean(checkIns.map { it.craving }),
            averagePerceivedControl = mean(checkIns.map { it.perceivedControl }),
            copingSessionsCompleted = copingSessions.size,
            configuredZonesCount = zonesCount,
            ruleVersion = settings.ruleVersion,
            thresholdsSummary = "Impulso ≥${settings.cravingThreshold}/10 · Margen ≤${settings.controlThreshold}/10 · Máx ${settings.maxDailyNotifications}/día",
            milestoneReflections = milestones.map { it.toExport() },
            proximalOutcome = proximal.toExport(),
            adherenceSinceStartPercent = adherenceSinceStart?.percent,
            daysSinceFirstCheckIn = adherenceSinceStart?.daysElapsed ?: 0,
            noticeUtility = noticeUtility.toExport(),
            sinceLastSummary = sinceLastSummary,
            firstCheckInIso = checkIns.minOfOrNull { it.timestampMillis }?.let { Instant.ofEpochMilli(it).toString() }
        )
    }

    fun toJson(summary: AgreedClinicalSummaryExport): String = prettyJson.encodeToString(summary)

    /** Para pegar en un mensaje o un correo: se lee sin abrir nada. */
    fun toPlainText(summary: AgreedClinicalSummaryExport): String = buildString {
        appendLine("BRÚJULA · Resumen para enfermería")
        appendLine("Generado: ${localDay(summary.generatedAtIso)}")
        appendLine("Semana ${summary.programWeek} de 12 · Meta: ${summary.goal}")
        appendLine()
        summary.sinceLastSummary?.let { since ->
            appendSince(since)
            appendLine()
            appendLine("Desde el primer registro:")
        }
        appendLine("Registros: ${summary.totalCheckInsCompleted} · Días con registro (últimos 7): ${summary.last7DaysAdherencePercent} %")
        summary.adherenceSinceStartPercent?.let { percent ->
            appendLine(
                "Días con registro desde el primero (${summary.daysSinceFirstCheckIn} días): $percent % · " +
                    "objetivo exploratorio ≥${Adherence.EXPLORATORY_TARGET_PERCENT} %"
            )
        }
        appendLine("Medias 0-10 · ánimo ${one(summary.averageMood)} · impulso ${one(summary.averageCraving)} · margen ${one(summary.averagePerceivedControl)}")
        appendLine("Pausas de calma hechas: ${summary.copingSessionsCompleted}")
        summary.proximalOutcome?.let { outcome ->
            appendLine()
            appendLine("Tras un momento intenso (${outcome.reevaluationsCompleted} reevaluaciones):")
            appendLine("- El impulso bajó en ${outcome.timesCravingEased} de ${outcome.reevaluationsCompleted}")
            appendLine("- Cambio medio del impulso: ${signed(outcome.meanCravingChange)} · del margen: ${signed(outcome.meanPerceivedControlChange)}")
            outcome.byCopingTool.forEach { tool ->
                appendLine("- ${tool.tool} (${tool.timesUsedBeforeReevaluation}): impulso ${signed(tool.meanCravingChange)}")
            }
        }
        summary.noticeUtility?.let { notices ->
            appendLine()
            appendLine(
                "Avisos recibidos: ${notices.noticesSent} · valorados ${notices.noticesRated} " +
                    "(útiles ${notices.useful}, en mal momento ${notices.untimely}, repetidos ${notices.repeated})"
            )
        }
        if (summary.milestoneReflections.isNotEmpty()) {
            appendLine()
            summary.milestoneReflections.forEach { m ->
                appendLine(
                    "Semana ${m.checkpointWeek}: ${m.daysUsedLastMonth} días de consumo en el mes, " +
                        "${m.lossOfControlEpisodes} episodios de desborde, bienestar ${m.wellbeingScore}/10, meta ${m.goalAttainmentScore}/10"
                )
            }
        }
        appendLine()
        appendLine("Reglas v${summary.ruleVersion}: ${summary.thresholdsSummary}")
        append(summary.privacyNotice)
    }

    private fun StringBuilder.appendSince(since: SinceLastSummaryExport) {
        appendLine("Desde el resumen anterior (${localDay(since.fromIso)}):")
        appendLine("- Registros: ${since.checkIns} · días con registro: ${since.daysWithCheckInPercent} %")
        val mood = since.averageMood
        val craving = since.averageCraving
        val control = since.averagePerceivedControl
        if (mood != null && craving != null && control != null) {
            appendLine("- Medias 0-10 · ánimo ${one(mood)} · impulso ${one(craving)} · margen ${one(control)}")
        }
        appendLine("- Pausas de calma hechas: ${since.copingSessions}")
        since.proximalOutcome?.let {
            appendLine("- Tras un momento intenso, el impulso bajó en ${it.timesCravingEased} de ${it.reevaluationsCompleted}")
        }
        since.noticeUtility?.let {
            appendLine(
                "- Avisos recibidos: ${it.noticesSent} (útiles ${it.useful}, en mal momento ${it.untimely}, " +
                    "repetidos ${it.repeated})"
            )
        }
    }

    /** El día en la zona del teléfono, el mismo que se ve en pantalla. */
    private fun localDay(iso: String): String = Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate().toString()

    fun one(value: Float): String = String.format(Locale.ROOT, "%.1f", value).replace('.', ',')

    fun signed(value: Float): String {
        val text = one(kotlin.math.abs(value))
        return when {
            value > 0f -> "+$text"
            value < 0f -> "−$text"
            else -> text
        }
    }

    private fun mean(values: List<Int>): Float {
        if (values.isEmpty()) return 0f
        return (values.average().toFloat() * 10).roundToInt() / 10f
    }
}

internal fun ProximalOutcomeSummary.toExport(): ProximalOutcomeExport? = if (isEmpty) {
    null
} else {
    ProximalOutcomeExport(
        reevaluationsCompleted = pairs,
        timesCravingEased = easedCount,
        meanCravingChange = meanCravingChange,
        meanPerceivedControlChange = meanControlChange,
        byCopingTool = byTool.map {
            ToolOutcomeExport(
                tool = it.toolTitle,
                timesUsedBeforeReevaluation = it.uses,
                meanCravingChange = it.meanCravingChange,
                meanPerceivedControlChange = it.meanControlChange
            )
        }
    )
}

internal fun NoticeUtilitySummary.toExport(): NoticeUtilityExport? = if (isEmpty) {
    null
} else {
    NoticeUtilityExport(
        noticesSent = sent,
        noticesRated = rated,
        useful = useful,
        untimely = untimely,
        repeated = repeated
    )
}
