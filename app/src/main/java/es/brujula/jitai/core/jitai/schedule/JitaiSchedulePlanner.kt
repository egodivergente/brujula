package es.brujula.jitai.core.jitai.schedule

import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class TriggerKind {
    /** Volver a preguntar 20 minutos después de un impulso alto. */
    REEVALUATION,

    /** Empieza una franja que la persona marcó como sensible en «Mi día». */
    VULNERABLE_WINDOW
}

data class ScheduledTrigger(
    val kind: TriggerKind,
    val atMillis: Long,
    val planItemId: Long? = null
) {
    /** Identificador estable de la alarma: una para la reevaluación y una por ancla. */
    val requestCode: Int
        get() = when (kind) {
            TriggerKind.REEVALUATION -> JitaiSchedulePlanner.REEVALUATION_REQUEST_CODE
            TriggerKind.VULNERABLE_WINDOW -> JitaiSchedulePlanner.requestCodeForPlanItem(planItemId ?: 0L)
        }
}

/**
 * Decide CUÁNDO tiene que despertarse BRÚJULA sin que nadie abra la app. Es lógica pura
 * (sin Android) para poder probarla entera; quien pone las alarmas es [JitaiAlarmScheduler].
 *
 * Aquí solo se elige el momento. Si al llegar la hora se avisa o no (silencio, pausa de 4 h,
 * tope diario) lo sigue decidiendo `JitaiEngine`, con el estado de ese instante.
 */
object JitaiSchedulePlanner {

    const val REEVALUATION_REQUEST_CODE = 1
    private const val PLAN_REQUEST_BASE = 1_000
    private const val PLAN_REQUEST_SPAN = 1_000_000

    fun requestCodeForPlanItem(planItemId: Long): Int =
        PLAN_REQUEST_BASE + (planItemId % PLAN_REQUEST_SPAN).toInt()

    fun planTriggers(
        nowMillis: Long,
        settings: JitaiExperimentalSettings,
        dayPlan: List<DayPlanItem>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        deferredWindows: Collection<DeferredWindow> = emptyList()
    ): List<ScheduledTrigger> {
        // Sin avisos no hay nada que programar: no se despierta el teléfono para nada.
        if (!settings.notificationsEnabled) return emptyList()

        val triggers = mutableListOf<ScheduledTrigger>()

        if (settings.reevalDueAtMillis > nowMillis) {
            triggers += ScheduledTrigger(TriggerKind.REEVALUATION, settings.reevalDueAtMillis)
        }

        dayPlan
            .filter { it.isVulnerableWindow }
            .forEach { item ->
                val time = PlanTime.parse(item.timeLabel) ?: return@forEach
                val deferred = deferredWindows.firstOrNull {
                    !item.completed && it.belongsTo(item) && WindowDeferral.isTimely(it, nowMillis, zoneId)
                }
                triggers += ScheduledTrigger(
                    kind = TriggerKind.VULNERABLE_WINDOW,
                    // Lo ya hecho hoy no vuelve a sonar hoy; mañana el plan empieza de cero.
                    // Lo aplazado usa la misma alarma: sustituye a la de mañana, no se suma.
                    atMillis = deferred?.retryAtMillis?.coerceAtLeast(nowMillis + 1)
                        ?: nextOccurrence(time, nowMillis, zoneId, skipToday = item.completed),
                    planItemId = item.id
                )
            }

        return triggers.sortedBy { it.atMillis }
    }

    /**
     * Próxima vez que el reloj local marca [time]. Se calcula sobre la fecha (no sumando 24 h)
     * para que los cambios de hora no desplacen el aviso.
     */
    fun nextOccurrence(
        time: LocalTime,
        nowMillis: Long,
        zoneId: ZoneId,
        skipToday: Boolean = false
    ): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val today = ZonedDateTime.of(now.toLocalDate(), time, zoneId)
        if (!skipToday && today.toInstant().toEpochMilli() > nowMillis) {
            return today.toInstant().toEpochMilli()
        }
        return ZonedDateTime.of(now.toLocalDate().plusDays(1), time, zoneId)
            .toInstant()
            .toEpochMilli()
    }

    /** ¿Cae esa hora dentro de las horas de silencio? (para avisarlo en «Mi día»). */
    fun fallsInQuietHours(time: LocalTime, settings: JitaiExperimentalSettings): Boolean {
        val start = settings.quietHoursStartHour
        val end = settings.quietHoursEndHour
        if (start == end) return false
        return if (start > end) {
            time.hour >= start || time.hour < end
        } else {
            time.hour in start until end
        }
    }
}
