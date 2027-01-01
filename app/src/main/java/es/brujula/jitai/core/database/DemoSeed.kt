package es.brujula.jitai.core.database

import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.model.DayTimeBlock
import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.NoticeRating
import es.brujula.jitai.core.model.SubstanceContextTag
import es.brujula.jitai.core.model.ZoneCategory
import java.time.Instant
import java.time.ZoneId

/** Todo lo que trae una instalación nueva. Son datos inventados y la app lo dice. */
data class DemoSeed(
    val checkIns: List<EmaCheckInEntity>,
    val copingSessions: List<CopingSessionLogEntity>,
    val decisions: List<JitaiDecisionEntity>,
    val zones: List<PersonalZoneEntity>,
    val plan: List<DayPlanItemEntity>,
    val milestones: List<MilestoneReflectionEntity>
)

/**
 * Tres semanas de una persona que no existe, para que quien abra la app la vea funcionando
 * y no vacía. Los registros están escritos a mano; las decisiones NO: cada una sale de pasar
 * su registro por [JitaiEngine] con las reglas de fábrica, así que lo que se enseña es lo
 * que el motor haría de verdad.
 *
 * Es código puro (sin Android) para poder comprobarlo en una prueba.
 */
object DemoSeedBuilder {

    private const val MINUTE = 60_000L
    const val FIRST_DAY_AGO = 21

    private data class FollowUp(
        val afterMinutes: Int,
        val mood: Int,
        val craving: Int,
        val control: Int,
        val toolId: String? = null,
        val toolTitle: String? = null,
        val toolAfterMinutes: Int = 4,
        /** Qué le pareció el aviso de los 20 minutos. El último queda por valorar. */
        val noticeRating: NoticeRating? = NoticeRating.USEFUL
    )

    private data class Moment(
        val daysAgo: Int,
        val hour: Int,
        val minute: Int,
        val mood: Int,
        val craving: Int,
        val desire: Int,
        val control: Int,
        val note: String = "",
        val driving: Boolean = false,
        val followUp: FollowUp? = null
    )

    private val story = listOf(
        // Semana 1
        Moment(21, 20, 10, mood = 5, craving = 6, desire = 5, control = 5, note = "Primera semana. Cuesta, pero estoy aquí."),
        Moment(
            20, 22, 20, mood = 4, craving = 8, desire = 7, control = 3,
            note = "Viernes, mensajes en el grupo.",
            followUp = FollowUp(23, mood = 5, craving = 6, control = 5, toolId = "physiological_sigh", toolTitle = "Suspiro suave")
        ),
        Moment(19, 13, 0, mood = 6, craving = 3, desire = 4, control = 7, note = "Dormí bien."),
        Moment(
            18, 22, 15, mood = 5, craving = 7, desire = 6, control = 4,
            note = "Domingo por la noche, bajón.",
            followUp = FollowUp(24, mood = 5, craving = 4, control = 6, toolId = "urge_surfing_3m", toolTitle = "Dejar pasar la ola", toolAfterMinutes = 5)
        ),
        Moment(17, 19, 30, mood = 6, craving = 4, desire = 5, control = 6),
        Moment(15, 21, 0, mood = 7, craving = 2, desire = 6, control = 8, note = "Cena tranquila con un amigo."),
        // Semana 2
        Moment(14, 18, 40, mood = 6, craving = 3, desire = 5, control = 7),
        Moment(
            13, 23, 30, mood = 4, craving = 9, desire = 8, control = 2,
            note = "Me han escrito para quedar.",
            followUp = FollowUp(21, mood = 4, craving = 8, control = 3, toolId = "physiological_sigh", toolTitle = "Suspiro suave", toolAfterMinutes = 3)
        ),
        Moment(12, 12, 30, mood = 5, craving = 4, desire = 4, control = 6, note = "Hablé con la enfermera por la mañana."),
        Moment(11, 20, 0, mood = 6, craving = 3, desire = 5, control = 7),
        Moment(
            10, 22, 40, mood = 5, craving = 7, desire = 7, control = 4,
            note = "Solo en casa y sin plan.",
            followUp = FollowUp(25, mood = 6, craving = 5, control = 6, toolId = "grounding_54321", toolTitle = "Volver al cuerpo · 5 · 4 · 3", toolAfterMinutes = 6)
        ),
        Moment(8, 19, 10, mood = 7, craving = 2, desire = 6, control = 8, note = "Paseo largo."),
        // Semana 3
        Moment(7, 17, 45, mood = 6, craving = 3, desire = 5, control = 7),
        Moment(
            6, 22, 5, mood = 5, craving = 8, desire = 8, control = 3,
            note = "Otro viernes. Esta vez lo he visto venir.",
            followUp = FollowUp(22, mood = 6, craving = 4, control = 6, toolId = "physiological_sigh", toolTitle = "Suspiro suave")
        ),
        Moment(4, 21, 50, mood = 6, craving = 5, desire = 6, control = 6),
        Moment(
            3, 22, 50, mood = 5, craving = 7, desire = 6, control = 4,
            followUp = FollowUp(23, mood = 6, craving = 3, control = 7, toolId = "urge_surfing_3m", toolTitle = "Dejar pasar la ola", toolAfterMinutes = 5)
        ),
        Moment(2, 8, 30, mood = 5, craving = 7, desire = 4, control = 4, note = "De camino al trabajo.", driving = true),
        Moment(2, 20, 15, mood = 7, craving = 2, desire = 7, control = 8, note = "Buena tarde."),
        Moment(
            1, 21, 40, mood = 6, craving = 7, desire = 6, control = 5,
            note = "No me apetecía hacer nada; solo esperé.",
            followUp = FollowUp(21, mood = 6, craving = 7, control = 5, noticeRating = null)
        )
    )

    fun build(nowMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): DemoSeed {
        val settings = JitaiExperimentalSettings()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        fun at(daysAgo: Int, hour: Int, minute: Int): Long =
            today.minusDays(daysAgo.toLong()).atTime(hour, minute).atZone(zoneId).toInstant().toEpochMilli()

        val zones = demoZones()
        val plan = demoPlan()
        val plannedAlternative = plan.first { it.isVulnerableWindow }.toDomain()

        val checkIns = mutableListOf<EmaCheckInEntity>()
        val sessions = mutableListOf<CopingSessionLogEntity>()
        val decisions = mutableListOf<JitaiDecisionEntity>()
        var gentleOffers = 0

        fun record(decision: JitaiDecisionRecord, response: String? = null, rating: NoticeRating? = null) {
            decisions += decision.copy(
                userResponse = response ?: decision.userResponse,
                noticeRating = rating.takeIf { decision.wasNotified }
            ).toEntity()
        }

        for (moment in story) {
            val startedAt = at(moment.daysAgo, moment.hour, moment.minute)
            val origin = EmaCheckInEntity(
                timestampMillis = startedAt,
                mood = moment.mood,
                craving = moment.craving,
                sexualDesire = moment.desire,
                perceivedControl = moment.control,
                availableForSupport = true,
                isDriving = moment.driving,
                substanceTag = SubstanceContextTag.NONE.name,
                personalNote = moment.note,
                isReevaluation = false
            )
            checkIns += origin
            val first = JitaiEngine.evaluateCheckIn(origin.toDomain(), settings, plannedAlternative, startedAt)
            record(
                first.decision,
                when (first.decision.actionKind) {
                    JitaiActionKind.CHOOSE_COPING_OR_HUMAN -> JitaiDecisionRecord.RESPONSE_ACCEPTED
                    JitaiActionKind.OFFER_PLANNED_ALTERNATIVE ->
                        if (gentleOffers++ % 3 == 2) {
                            JitaiDecisionRecord.RESPONSE_DISMISSED
                        } else {
                            JitaiDecisionRecord.RESPONSE_ACCEPTED
                        }
                    else -> null
                }
            )

            val followUp = moment.followUp ?: continue
            if (followUp.toolId != null && followUp.toolTitle != null) {
                sessions += CopingSessionLogEntity(
                    timestampMillis = startedAt + followUp.toolAfterMinutes * MINUTE,
                    toolId = followUp.toolId,
                    toolTitle = followUp.toolTitle,
                    durationSeconds = 180,
                    helpfulRating = null
                )
            }
            if (first.scheduleReevalIn20Min) {
                record(
                    JitaiEngine.evaluateReevaluationDue(settings, startedAt + 20 * MINUTE, zoneId).decision,
                    JitaiDecisionRecord.RESPONSE_ACCEPTED,
                    followUp.noticeRating
                )
            }
            val followedAt = startedAt + followUp.afterMinutes * MINUTE
            val again = origin.copy(
                timestampMillis = followedAt,
                mood = followUp.mood,
                craving = followUp.craving,
                perceivedControl = followUp.control,
                personalNote = "",
                isReevaluation = true
            )
            checkIns += again
            val second = JitaiEngine.evaluateCheckIn(
                checkIn = again.toDomain(),
                settings = settings,
                plannedAlternative = plannedAlternative,
                nowMillis = followedAt,
                originCheckIn = origin.toDomain()
            )
            record(
                second.decision,
                when (second.decision.actionKind) {
                    JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT,
                    JitaiActionKind.OFFER_PLANNED_ALTERNATIVE -> JitaiDecisionRecord.RESPONSE_ACCEPTED
                    else -> null
                }
            )
        }

        // Dos disparos que no vienen de un registro: una franja sensible que se pospuso con
        // «Ahora no» y la entrada en una zona de atención.
        val slot = plan.first { it.isVulnerableWindow }.toDomain()
        record(
            JitaiEngine.evaluateVulnerableWindowStart(slot, settings, at(11, 21, 30), zoneId).decision,
            JitaiDecisionRecord.RESPONSE_SNOOZED_4H,
            NoticeRating.UNTIMELY
        )
        val attentionZone = zones.first { it.category == ZoneCategory.YELLOW.name }.toDomain()
        record(
            JitaiEngine.evaluateZoneEntry(attentionZone, settings, at(8, 19, 0), zoneId).decision,
            JitaiDecisionRecord.RESPONSE_ACCEPTED,
            NoticeRating.REPEATED
        )

        // El último registro es de hace un rato y su sugerencia sigue sin responder: es lo
        // que se ve en Inicio al abrir la app por primera vez.
        val latestAt = nowMillis - 42 * MINUTE
        val latest = EmaCheckInEntity(
            timestampMillis = latestAt,
            mood = 6,
            craving = 5,
            sexualDesire = 6,
            perceivedControl = 6,
            availableForSupport = true,
            isDriving = false,
            substanceTag = SubstanceContextTag.NONE.name,
            personalNote = "Día largo; con ganas de desconectar.",
            isReevaluation = false
        )
        checkIns += latest
        record(JitaiEngine.evaluateCheckIn(latest.toDomain(), settings, plannedAlternative, latestAt).decision)

        // Práctica suelta, fuera de cualquier momento intenso.
        sessions += CopingSessionLogEntity(
            timestampMillis = at(15, 21, 40),
            toolId = "soft_anchor",
            toolTitle = "Descanso nocturno",
            durationSeconds = 240,
            helpfulRating = null
        )
        sessions += CopingSessionLogEntity(
            timestampMillis = at(7, 18, 0),
            toolId = "box_breathing",
            toolTitle = "Equilibrio",
            durationSeconds = 180,
            helpfulRating = null
        )

        val milestones = listOf(
            MilestoneReflectionEntity(
                checkpointWeek = 0,
                timestampMillis = at(FIRST_DAY_AGO + 1, 18, 0),
                daysUsedLastMonth = 6,
                lossOfControlEpisodes = 3,
                wellbeingScore = 5,
                goalAttainmentScore = 4,
                reflectionNote = "Quiero cuidar mi sueño y recuperar fines de semana tranquilos."
            )
        )

        return DemoSeed(
            checkIns = checkIns.sortedBy { it.timestampMillis },
            copingSessions = sessions.sortedBy { it.timestampMillis },
            decisions = decisions.sortedBy { it.timestampMillis },
            zones = zones,
            plan = plan,
            milestones = milestones
        )
    }

    private fun demoZones() = listOf(
        PersonalZoneEntity(
            name = "Paseo del parque",
            category = ZoneCategory.GREEN.name,
            relativeX = -0.42f,
            relativeY = -0.34f,
            latitude = 40.4153,
            longitude = -3.6845,
            radiusMeters = 320,
            anchorReminder = "Caminar despacio quince minutos me despeja.",
            enabled = true
        ),
        PersonalZoneEntity(
            name = "Casa de un amigo",
            category = ZoneCategory.GREEN.name,
            relativeX = 0.36f,
            relativeY = -0.22f,
            latitude = 40.4329,
            longitude = -3.7007,
            radiusMeters = 240,
            anchorReminder = "Un lugar tranquilo donde hablar sin juicio.",
            enabled = true
        ),
        PersonalZoneEntity(
            name = "Zona de ocio nocturno",
            category = ZoneCategory.YELLOW.name,
            relativeX = 0.16f,
            relativeY = 0.28f,
            latitude = 40.4202,
            longitude = -3.7058,
            radiusMeters = 300,
            anchorReminder = "Parar un segundo y ver qué me apetece de verdad.",
            enabled = true
        ),
        PersonalZoneEntity(
            name = "Entorno de madrugada",
            category = ZoneCategory.RED.name,
            relativeX = -0.28f,
            relativeY = 0.44f,
            latitude = 40.4095,
            longitude = -3.7012,
            radiusMeters = 250,
            anchorReminder = "Mañana quiero despertarme descansado.",
            enabled = true
        )
    )

    private fun demoPlan() = listOf(
        DayPlanItemEntity(
            title = "Movimiento suave y desayuno tranquilo",
            timeBlock = DayTimeBlock.MORNING.name,
            timeLabel = "10:00",
            isVulnerableWindow = false,
            chosenAlternative = "Estirar diez minutos junto a la ventana",
            completed = false
        ),
        DayPlanItemEntity(
            title = "Caída de la tarde con cansancio",
            timeBlock = DayTimeBlock.NIGHT.name,
            timeLabel = "21:30",
            isVulnerableWindow = true,
            chosenAlternative = "Ducha templada, cena rica y escribir a un amigo",
            completed = false
        ),
        DayPlanItemEntity(
            title = "Si me desvelo de madrugada",
            timeBlock = DayTimeBlock.LATE_NIGHT.name,
            timeLabel = "01:30",
            isVulnerableWindow = true,
            chosenAlternative = "Dejar el móvil fuera, respirar 4·2·6 y luz cálida",
            completed = false
        )
    )
}
