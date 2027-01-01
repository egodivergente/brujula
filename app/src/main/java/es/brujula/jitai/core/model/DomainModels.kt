package es.brujula.jitai.core.model

import kotlinx.serialization.Serializable

enum class ThemePreference(val label: String) {
    SYSTEM("Automático"),
    LIGHT("Claro marfil"),
    DARK("Noche petróleo")
}

enum class ProgramGoalType(val title: String, val summary: String) {
    HARM_REDUCTION(
        "Hoy, sin consumir",
        "Centrarme en pasar hoy sin consumir y pedir apoyo si lo necesito."
    ),
    TEMPORARY_PAUSE(
        "Tomarme una pausa",
        "Abrir espacio durante unas semanas a mi propio ritmo."
    ),
    ABSTINENCE(
        "Caminar sin consumo",
        "Sostener mis días con apoyo cercano, sin culpa si hay un tropiezo."
    );

    companion object {
        val DEFAULT = ABSTINENCE

        fun fromStored(name: String?): ProgramGoalType =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * Representación visual no diagnóstica de la brújula según el último autoinforme o contexto.
 * Nunca etiqueta patología; refleja suavemente el rumbo percibido.
 */
enum class CompassBearingState(
    val shortTitle: String,
    val poeticReading: String
) {
    SERENE_HORIZON(
        shortTitle = "Aguas tranquilas",
        poeticReading = "Hay espacio y calma para elegir tu ritmo."
    ),
    VITAL_AUTONOMY(
        shortTitle = "Pulso vital",
        poeticReading = "Tu energía y tu deseo te pertenecen, en calma."
    ),
    ATTENTIVE_BREEZE(
        shortTitle = "Brisa cambiante",
        poeticReading = "Bajar media marcha puede devolverte claridad."
    ),
    INTENSE_SWELL(
        shortTitle = "Oleaje intenso",
        poeticReading = "Respira aquí un instante; no tienes que decidir deprisa."
    )
}

/**
 * Lo que dibuja la brújula, y nada más que eso: cuánto margen y cuánto impulso había en el
 * último registro. La aguja se inclina hacia lo que pesa más (margen a la izquierda, impulso
 * a la derecha) y cada lado del bisel se llena en proporción. Es una lectura, no un juicio:
 * el deseo sexual no entra en ella.
 */
data class CompassReading(
    /** 0..1: margen percibido del último registro. */
    val marginFraction: Float,
    /** 0..1: impulso del último registro. */
    val impulseFraction: Float,
    /** Grados desde el norte. Negativo = hacia el margen; positivo = hacia el impulso. */
    val leanDeg: Float,
    val hasData: Boolean
) {
    companion object {
        /** Inclinación máxima de la aguja, a cada lado. */
        const val MAX_LEAN_DEG = 60f
        val NEUTRAL = CompassReading(0f, 0f, 0f, hasData = false)

        fun of(checkIn: EmaCheckIn?): CompassReading {
            if (checkIn == null) return NEUTRAL
            val margin = checkIn.perceivedControl.coerceIn(0, 10)
            val impulse = checkIn.craving.coerceIn(0, 10)
            return CompassReading(
                marginFraction = margin / 10f,
                impulseFraction = impulse / 10f,
                leanDeg = (impulse - margin) / 10f * MAX_LEAN_DEG,
                hasData = true
            )
        }
    }
}

/**
 * Etiqueta de versiones anteriores. Ya no se pide ni se enseña; se conserva para poder leer
 * los registros que la llevan sin migrar la base de datos.
 */
enum class SubstanceContextTag(val label: String) {
    NONE("Sin especificar"),
    STIMULANTS("Estimulantes"),
    COMBINED("Combinado"),
    OTHER("Otro contexto")
}

@Serializable
data class EmaCheckIn(
    val id: Long = 0,
    val timestampMillis: Long,
    val mood: Int,                    // 0..10
    val craving: Int,                 // 0..10
    val sexualDesire: Int,            // 0..10 (independiente, nunca dispara alerta aislado)
    val perceivedControl: Int,        // 0..10
    val availableForSupport: Boolean, // receptividad
    val isDriving: Boolean,           // seguridad: ausencia de conducción requerida
    val substanceTag: String = SubstanceContextTag.NONE.name,
    val personalNote: String = "",
    val isReevaluation: Boolean = false
)

enum class ZoneCategory(
    val title: String,
    val shortBadge: String,
    val clinicalMeaning: String
) {
    GREEN(
        title = "Espacio refugio",
        shortBadge = "Refugio",
        clinicalMeaning = "Lugar que te aporta descanso, calma o buena compañía."
    ),
    YELLOW(
        title = "Zona de atención",
        shortBadge = "Atención",
        clinicalMeaning = "Un entorno donde viene bien parar un segundo y escucharte."
    ),
    RED(
        title = "Zona sensible",
        shortBadge = "Sensible",
        clinicalMeaning = "Solo te invita suavemente a ver cómo estás, sin dar nada por hecho."
    )
}

@Serializable
data class PersonalZone(
    val id: Long = 0,
    val name: String,
    val category: ZoneCategory,
    val relativeX: Float,             // Coordenada métrica local en plano (-1f..1f = ±1.5 km)
    val relativeY: Float,
    val latitude: Double? = null,     // Opcional, solo procesado en el teléfono
    val longitude: Double? = null,
    val radiusMeters: Int = 250,
    val anchorReminder: String = "",
    val enabled: Boolean = true
)

enum class DayTimeBlock(val label: String, val hoursHint: String) {
    MORNING("Mañana", "09:00"),
    AFTERNOON("Tarde", "17:30"),
    NIGHT("Noche", "22:00"),
    LATE_NIGHT("Madrugada", "01:30")
}

@Serializable
data class DayPlanItem(
    val id: Long = 0,
    val title: String,
    val timeBlock: DayTimeBlock,
    val timeLabel: String,
    val isVulnerableWindow: Boolean,
    val chosenAlternative: String,
    val completed: Boolean = false
)

@Serializable
data class CopingSessionLog(
    val id: Long = 0,
    val timestampMillis: Long,
    val toolId: String,
    val toolTitle: String,
    val durationSeconds: Int,
    val helpfulRating: Int? = null
)

@Serializable
data class MilestoneReflection(
    val id: Long = 0,
    val checkpointWeek: Int,         // 0 (Inicio), 6 (Semana 6), 12 (Semana 12)
    val timestampMillis: Long,
    val daysUsedLastMonth: Int,
    val lossOfControlEpisodes: Int,
    val wellbeingScore: Int,         // 0..10
    val goalAttainmentScore: Int,    // 0..10
    val reflectionNote: String = ""
)

enum class JitaiTriggerSource(val label: String) {
    EMA_COMPLETED("Tras un registro"),
    TWENTY_MIN_REEVAL("A los 20 minutos"),
    ZONE_ENTRY("Zona cercana"),
    VULNERABLE_SLOT("Franja sensible"),
    MANUAL_REQUEST("A petición")
}

enum class JitaiActionKind {
    NONE,
    CHOOSE_COPING_OR_HUMAN,

    /** Segundo escalón: tras la pausa el impulso sigue alto y se antepone el apoyo humano. */
    PRIORITIZE_HUMAN_SUPPORT,
    OFFER_PLANNED_ALTERNATIVE,
    INVITE_NEUTRAL_CHECKIN,
    INVITE_CRAVING_REEVALUATION,
    SUPPRESSED_BY_RULE
}

/**
 * Qué le pareció un aviso a quien lo recibió. Es la medida con la que se calibran las reglas:
 * sin ella solo se sabe que el aviso salió, no si ayudó.
 */
enum class NoticeRating(val label: String) {
    // El nombre se guarda en la base de datos: no cambiarlo.
    USEFUL("Me vino bien"),
    UNTIMELY("Mal momento"),
    REPEATED("Repetido");

    companion object {
        fun fromStored(name: String?): NoticeRating? = entries.firstOrNull { it.name == name }
    }
}

@Serializable
data class JitaiDecisionRecord(
    val id: Long = 0,
    val timestampMillis: Long,
    val triggerSource: JitaiTriggerSource,
    val actionKind: JitaiActionKind,
    val headline: String,
    val explanation: String,
    val ruleTrace: String,
    val wasNotified: Boolean = false,
    val userResponse: String = RESPONSE_PENDING,
    /** Solo tiene sentido si [wasNotified]; nulo = sin valorar. */
    val noticeRating: NoticeRating? = null
) {
    companion object {
        // Se guardan como texto en la base de datos: no cambiar los valores.
        const val RESPONSE_PENDING = "PENDIENTE"
        const val RESPONSE_ACCEPTED = "ACEPTADO"
        const val RESPONSE_SNOOZED_4H = "POSPUESTO_4H"
        const val RESPONSE_DISMISSED = "DESCARTADO"
    }
}

@Serializable
data class NurseNavigatorProfile(
    // Perfil de ejemplo, sin nombre ni teléfono hasta que la persona pone los de su centro.
    val nurseName: String = "Tu enfermera referente",
    val centerName: String = "Centro ambulatorio de adicciones",
    val phone: String = "",
    val contactChannelNote: String = "Contacto directo en horario asistencial",
    val scheduleLabel: String = "Lunes a viernes · 09:00 – 17:00",
    val responseSlaLabel: String = "Respuesta habitual en el día laborable"
)

@Serializable
data class JitaiExperimentalSettings(
    val cravingThreshold: Int = 7,
    val controlThreshold: Int = 3,
    val maxDailyNotifications: Int = 2,
    val quietHoursStartHour: Int = 23,
    val quietHoursEndHour: Int = 8,
    val rejectionPauseHours: Int = 4,
    val pausedUntilMillis: Long = 0L,
    val reevalDueAtMillis: Long = 0L,
    val notificationsSentToday: Int = 0,
    val notificationsEpochDay: Long = 0L,
    val optionalGpsEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val discreetModeEnabled: Boolean = false,
    /** Oculta el contenido en «recientes» y bloquea las capturas de pantalla. */
    val screenShieldEnabled: Boolean = true,
    /** Pide la huella, la cara o el PIN del teléfono para entrar. Opcional y apagado. */
    val appLockEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val largeTextEnabled: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val personalMotto: String = "Respiro primero; elijo mi siguiente paso.",
    val programGoal: ProgramGoalType = ProgramGoalType.DEFAULT,
    val currentProgramWeek: Int = 4,
    /** Qué es para la persona «perder el control»: lo define ella y no sale del teléfono. */
    val lossOfControlDefinition: String = "",
    val activeZoneId: Long? = null,
    /** La app sigue con los datos inventados con los que se instala (ver `DemoSeed`). */
    val showcaseDataActive: Boolean = false,
    /** Hasta dónde llegaban los últimos resúmenes compartidos. */
    val summaryAnchors: SummaryAnchors = SummaryAnchors(),
    /** La bienvenida se enseña una sola vez. */
    val welcomeSeen: Boolean = false,
    val ruleVersion: Int = 1,
    val ruleChangeHistory: List<String> = listOf(
        "v1 · Sensibilidad inicial: impulso ≥7/10 o margen ≤3/10, máx. 2 avisos/día, pausa 4 h."
    )
)

data class BreathingPattern(
    val id: String,
    val title: String,
    val shortTag: String,
    val subtitle: String,
    val inhaleSec: Int,
    val holdAfterInhaleSec: Int,
    val exhaleSec: Int,
    val holdAfterExhaleSec: Int,
    val recommendedCycles: Int
)

data class CopingExerciseCard(
    val id: String,
    val title: String,
    val durationLabel: String,
    val category: String,
    val summary: String,
    val steps: List<String>
)

data class PrivateMilestoneBadge(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progressLabel: String
)

@Serializable
data class AgreedClinicalSummaryExport(
    val generatedAtIso: String,
    val privacyNotice: String,
    val programWeek: Int,
    val goal: String,
    val totalCheckInsCompleted: Int,
    val last7DaysAdherencePercent: Int,
    val averageMood: Float,
    val averageCraving: Float,
    val averagePerceivedControl: Float,
    val copingSessionsCompleted: Int,
    val configuredZonesCount: Int,
    val ruleVersion: Int,
    val thresholdsSummary: String,
    val milestoneReflections: List<MilestoneReflectionExport>,
    val proximalOutcome: ProximalOutcomeExport? = null,
    /** Días con registro desde el primero, en %. Nulo si aún no hay ninguno. */
    val adherenceSinceStartPercent: Int? = null,
    val daysSinceFirstCheckIn: Int = 0,
    val noticeUtility: NoticeUtilityExport? = null,
    /** Lo ocurrido desde el resumen anterior. Nulo si no se compartió otro antes. */
    val sinceLastSummary: SinceLastSummaryExport? = null,
    /** Cuándo fue el primer registro: si cambia entre dos resúmenes, se borraron los datos. */
    val firstCheckInIso: String? = null
)

/** Lo ocurrido desde el resumen anterior. Las medias son nulas si no hubo registros. */
@Serializable
data class SinceLastSummaryExport(
    val fromIso: String,
    val checkIns: Int,
    val daysWithCheckInPercent: Int,
    val averageMood: Float? = null,
    val averageCraving: Float? = null,
    val averagePerceivedControl: Float? = null,
    val copingSessions: Int,
    val proximalOutcome: ProximalOutcomeExport? = null,
    val noticeUtility: NoticeUtilityExport? = null
)

/** Qué les pareció a las personas los avisos que recibieron (solo recuentos). */
@Serializable
data class NoticeUtilityExport(
    val noticesSent: Int,
    val noticesRated: Int,
    val useful: Int,
    val untimely: Int,
    val repeated: Int
)

/**
 * Un hito tal como sale en el resumen: solo las cifras. La nota personal es texto libre
 * (puede nombrar personas, lugares o sustancias) y no sale del teléfono.
 */
@Serializable
data class MilestoneReflectionExport(
    val checkpointWeek: Int,
    val daysUsedLastMonth: Int,
    val lossOfControlEpisodes: Int,
    val wellbeingScore: Int,
    val goalAttainmentScore: Int
)

fun MilestoneReflection.toExport(): MilestoneReflectionExport = MilestoneReflectionExport(
    checkpointWeek = checkpointWeek,
    daysUsedLastMonth = daysUsedLastMonth,
    lossOfControlEpisodes = lossOfControlEpisodes,
    wellbeingScore = wellbeingScore,
    goalAttainmentScore = goalAttainmentScore
)

/** Qué pasó con el impulso al volver a mirarlo tras un momento intenso (sin notas ni lugares). */
@Serializable
data class ProximalOutcomeExport(
    val reevaluationsCompleted: Int,
    val timesCravingEased: Int,
    val meanCravingChange: Float,
    val meanPerceivedControlChange: Float,
    val byCopingTool: List<ToolOutcomeExport>
)

@Serializable
data class ToolOutcomeExport(
    val tool: String,
    val timesUsedBeforeReevaluation: Int,
    val meanCravingChange: Float,
    val meanPerceivedControlChange: Float
)
