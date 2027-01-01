package es.brujula.jitai.core.demo

import es.brujula.jitai.core.data.AgreedSummary
import es.brujula.jitai.core.database.DemoSeedBuilder
import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.jitai.ProximalOutcomeSummary
import es.brujula.jitai.core.jitai.ProximalOutcomes
import es.brujula.jitai.core.model.AgreedClinicalSummaryExport
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class TourVisual { CHECK_IN, DECISION, BREATH, NOTIFICATION, REEVALUATION, HUMAN, OUTCOME, NURSE }

data class TourBeat(
    val visual: TourVisual,
    val clock: String,
    val title: String,
    val body: String,
    val checkIn: EmaCheckIn? = null,
    val decision: JitaiDecisionRecord? = null
)

data class Tour(
    val beats: List<TourBeat>,
    val outcome: ProximalOutcomeSummary,
    val summary: AgreedClinicalSummaryExport,
    val settings: JitaiExperimentalSettings
)

/**
 * El recorrido de un minuto: un momento intenso contado de principio a fin. No es un vídeo:
 * cada decisión que enseña sale de pasar el registro de la escena por [JitaiEngine] con las
 * reglas de fábrica. No escribe en la base de datos ni programa ninguna alarma.
 */
object TourScript {

    const val BEAT_MILLIS = 7_500L
    private const val MINUTE = 60_000L

    /** Un viernes cualquiera: para las reglas solo cuenta la hora. */
    private val SCRIPT_DAY: LocalDate = LocalDate.of(2026, 1, 16)

    fun build(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Tour {
        val settings = JitaiExperimentalSettings()
        val startedAt = SCRIPT_DAY.atTime(21, 40).atZone(zoneId).toInstant().toEpochMilli()

        val intense = EmaCheckIn(
            timestampMillis = startedAt,
            mood = 4,
            craving = 8,
            sexualDesire = 7,
            perceivedControl = 3,
            availableForSupport = true,
            isDriving = false
        )
        val firstDecision = JitaiEngine.evaluateCheckIn(intense, settings, null, startedAt).decision
        val invitation = JitaiEngine.evaluateReevaluationDue(settings, startedAt + 20 * MINUTE, zoneId).decision

        val eased = intense.copy(
            timestampMillis = startedAt + 21 * MINUTE,
            mood = 5,
            craving = 4,
            perceivedControl = 6,
            isReevaluation = true
        )
        val easedDecision = JitaiEngine.evaluateCheckIn(eased, settings, null, eased.timestampMillis, intense).decision

        val stuck = intense.copy(timestampMillis = startedAt + 21 * MINUTE, isReevaluation = true)
        val stuckDecision = JitaiEngine.evaluateCheckIn(stuck, settings, null, stuck.timestampMillis, intense).decision

        val seed = DemoSeedBuilder.build(nowMillis, zoneId)
        val seedCheckIns = seed.checkIns.map { it.toDomain() }
        val seedSessions = seed.copingSessions.map { it.toDomain() }

        val beats = listOf(
            TourBeat(
                visual = TourVisual.CHECK_IN,
                clock = "Viernes · 21:40",
                title = "Un momento intenso",
                body = "Diez segundos y cuatro deslizadores. Aquí, mucho impulso y poco margen. " +
                    "El deseo se anota, pero nunca activa nada.",
                checkIn = intense
            ),
            TourBeat(
                visual = TourVisual.DECISION,
                clock = "21:40",
                title = "El motor decide y dice por qué",
                body = "Reglas escritas por personas, las mismas cada día. Sin nube ni caja negra: " +
                    "cada decisión deja a la vista la regla que la produjo.",
                checkIn = intense,
                decision = firstDecision
            ),
            TourBeat(
                visual = TourVisual.BREATH,
                clock = "21:42",
                title = "Un minuto de pausa",
                body = "Elige la persona: respirar o hablar con su enfermera. Esta vez, respirar.",
                checkIn = intense
            ),
            TourBeat(
                visual = TourVisual.NOTIFICATION,
                clock = "22:00",
                title = "Veinte minutos después",
                body = "Un solo aviso y con texto neutro: quien vea la pantalla no sabe de qué va. " +
                    "Como mucho dos al día, ninguno en las horas de silencio, y «Ahora no» los calla cuatro horas.",
                decision = invitation
            ),
            TourBeat(
                visual = TourVisual.REEVALUATION,
                clock = "22:01",
                title = "Volver a sentir",
                body = "El bucle se cierra: queda anotado qué pasó con el impulso después del recurso.",
                checkIn = eased,
                decision = easedDecision
            ),
            TourBeat(
                visual = TourVisual.HUMAN,
                clock = "Y si no afloja",
                title = "Primero, una persona",
                body = "Si tras la pausa sigue igual, la app no repite lo mismo: pone delante a la " +
                    "enfermera. El 112 y el 024 quedan a un toque.",
                checkIn = stuck,
                decision = stuckDecision
            ),
            TourBeat(
                visual = TourVisual.OUTCOME,
                clock = "Con las semanas",
                title = "Lo que me ayuda",
                body = "Cada persona ve qué le funciona a ella. Con palabras, sin cifras ni rachas."
            ),
            TourBeat(
                visual = TourVisual.NURSE,
                clock = "En consulta",
                title = "Lo que ve la enfermera",
                body = "Una página que la persona decide si comparte. Sin notas, sin lugares, sin " +
                    "coordenadas. También en FHIR."
            )
        )

        return Tour(
            beats = beats,
            outcome = ProximalOutcomes.summarize(seedCheckIns, seedSessions),
            summary = AgreedSummary.build(
                settings = settings,
                checkIns = seedCheckIns,
                zonesCount = seed.zones.size,
                copingSessions = seedSessions,
                milestones = seed.milestones.map { it.toDomain() },
                adherenceLast7DaysPercent = daysWithCheckInPercent(seedCheckIns, nowMillis, zoneId),
                generatedAtIso = Instant.ofEpochMilli(nowMillis).toString()
            ),
            settings = settings
        )
    }

    private fun daysWithCheckInPercent(checkIns: List<EmaCheckIn>, nowMillis: Long, zoneId: ZoneId): Int {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val firstDay = today.minusDays(6)
        val days = checkIns
            .map { Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate() }
            .filter { !it.isBefore(firstDay) && !it.isAfter(today) }
            .toSet()
            .size
        return (days / 7f * 100f).roundToInt().coerceIn(0, 100)
    }
}
