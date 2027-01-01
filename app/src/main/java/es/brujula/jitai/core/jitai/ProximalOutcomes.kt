package es.brujula.jitai.core.jitai

import es.brujula.jitai.core.model.CopingSessionLog
import es.brujula.jitai.core.model.EmaCheckIn
import kotlin.math.roundToInt

/** Un momento intenso y el «volver a sentir» que lo siguió. */
data class ProximalPair(
    val origin: EmaCheckIn,
    val followUp: EmaCheckIn,
    /** Recursos de calma usados entre ambos registros. */
    val tools: List<CopingSessionLog>
) {
    /** Negativo = el impulso ha bajado. */
    val cravingChange: Int get() = followUp.craving - origin.craving

    /** Positivo = hay más margen. */
    val controlChange: Int get() = followUp.perceivedControl - origin.perceivedControl

    val minutesBetween: Int
        get() = ((followUp.timestampMillis - origin.timestampMillis) / 60_000L).toInt()
}

data class ToolOutcome(
    val toolId: String,
    val toolTitle: String,
    val uses: Int,
    val meanCravingChange: Float,
    val meanControlChange: Float
) {
    val trend: OutcomeTrend get() = OutcomeTrend.of(meanCravingChange)
}

/** Lectura cualitativa del cambio medio del impulso (la app evita enseñar cifras). */
enum class OutcomeTrend(val reading: String) {
    EASED_A_LOT("el impulso suele aflojar bastante"),
    EASED("el impulso suele aflojar un poco"),
    SIMILAR("el impulso se queda parecido"),
    ROSE("el impulso a veces sube");

    companion object {
        fun of(meanCravingChange: Float): OutcomeTrend = when {
            meanCravingChange <= -3f -> EASED_A_LOT
            meanCravingChange <= -1f -> EASED
            meanCravingChange < 1f -> SIMILAR
            else -> ROSE
        }
    }
}

data class ProximalOutcomeSummary(
    val pairs: Int,
    val easedCount: Int,
    val meanCravingChange: Float,
    val meanControlChange: Float,
    val byTool: List<ToolOutcome>,
    /** Las veces que el impulso se volvió a mirar sin haber usado ningún recurso. */
    val withoutTool: ToolOutcome?
) {
    val isEmpty: Boolean get() = pairs == 0

    /** Con pocos registros esto es una pista, no una conclusión. */
    val isAnecdotal: Boolean get() = pairs < MIN_PAIRS_FOR_PATTERN

    companion object {
        const val MIN_PAIRS_FOR_PATTERN = 5
        val EMPTY = ProximalOutcomeSummary(0, 0, 0f, 0f, emptyList(), null)
    }
}

/**
 * Resultado proximal del JITAI: ¿qué pasó con el impulso unos minutos después de un momento
 * intenso, y qué recurso se había usado entre medias? Es lo que cierra el bucle entre
 * «ofrecer apoyo» y «saber si sirvió».
 *
 * Solo describe lo ocurrido: no cambia ninguna regla por su cuenta. Y, como el motor, nunca
 * mira el deseo sexual.
 */
object ProximalOutcomes {

    /** Más allá de este margen ya no es la misma ola: no se empareja. */
    const val MAX_WINDOW_MILLIS = 90L * 60_000L
    private const val NO_TOOL_ID = "none"

    /** El registro que originó una reevaluación: el último no reevaluado dentro del margen. */
    fun findOrigin(
        checkIns: List<EmaCheckIn>,
        followUpTimestampMillis: Long
    ): EmaCheckIn? = checkIns
        .asSequence()
        .filter { !it.isReevaluation }
        .filter { it.timestampMillis < followUpTimestampMillis }
        .filter { followUpTimestampMillis - it.timestampMillis <= MAX_WINDOW_MILLIS }
        .maxByOrNull { it.timestampMillis }

    fun pairs(
        checkIns: List<EmaCheckIn>,
        copingSessions: List<CopingSessionLog>
    ): List<ProximalPair> {
        val followUps = checkIns.filter { it.isReevaluation }.sortedBy { it.timestampMillis }
        val usedOrigins = mutableSetOf<Long>()
        val result = mutableListOf<ProximalPair>()

        for (followUp in followUps) {
            val origin = findOrigin(
                checkIns.filter { it.timestampMillis !in usedOrigins },
                followUp.timestampMillis
            ) ?: continue
            usedOrigins += origin.timestampMillis
            val tools = copingSessions
                .filter { it.timestampMillis > origin.timestampMillis && it.timestampMillis <= followUp.timestampMillis }
                .sortedBy { it.timestampMillis }
            result += ProximalPair(origin, followUp, tools)
        }
        return result
    }

    fun summarize(
        checkIns: List<EmaCheckIn>,
        copingSessions: List<CopingSessionLog>
    ): ProximalOutcomeSummary = summarizePairs(pairs(checkIns, copingSessions))

    fun summarizePairs(all: List<ProximalPair>): ProximalOutcomeSummary {
        if (all.isEmpty()) return ProximalOutcomeSummary.EMPTY

        val byTool = all
            .flatMap { pair -> pair.tools.distinctBy { it.toolId }.map { it to pair } }
            .groupBy({ it.first.toolId }, { it })
            .map { (toolId, entries) ->
                ToolOutcome(
                    toolId = toolId,
                    toolTitle = entries.last().first.toolTitle,
                    uses = entries.size,
                    meanCravingChange = mean(entries.map { it.second.cravingChange }),
                    meanControlChange = mean(entries.map { it.second.controlChange })
                )
            }
            .sortedWith(compareBy<ToolOutcome> { it.meanCravingChange }.thenByDescending { it.uses })

        val unaided = all.filter { it.tools.isEmpty() }
        val withoutTool = if (unaided.isEmpty()) {
            null
        } else {
            ToolOutcome(
                toolId = NO_TOOL_ID,
                toolTitle = "Sin usar ningún recurso",
                uses = unaided.size,
                meanCravingChange = mean(unaided.map { it.cravingChange }),
                meanControlChange = mean(unaided.map { it.controlChange })
            )
        }

        return ProximalOutcomeSummary(
            pairs = all.size,
            easedCount = all.count { it.cravingChange < 0 },
            meanCravingChange = mean(all.map { it.cravingChange }),
            meanControlChange = mean(all.map { it.controlChange }),
            byTool = byTool,
            withoutTool = withoutTool
        )
    }

    private fun mean(values: List<Int>): Float {
        if (values.isEmpty()) return 0f
        return (values.average() * 10).roundToInt() / 10f
    }
}
