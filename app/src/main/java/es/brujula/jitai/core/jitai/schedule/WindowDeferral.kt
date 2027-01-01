package es.brujula.jitai.core.jitai.schedule

import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Recordatorio de una franja que cedió el paso a una reevaluación y espera su turno. */
data class DeferredWindow(
    val planItemId: Long,
    val windowKey: String,
    val originalAtMillis: Long,
    val retryAtMillis: Long
) {
    fun belongsTo(item: DayPlanItem): Boolean =
        windowKey == PromptLedger.windowKey(item.id, item.timeLabel)

    fun encode(): String = "$planItemId|$windowKey|$originalAtMillis|$retryAtMillis"

    companion object {
        fun decode(text: String): DeferredWindow? {
            val parts = text.split('|')
            if (parts.size != 4) return null
            return DeferredWindow(
                planItemId = parts[0].toLongOrNull() ?: return null,
                windowKey = parts[1],
                originalAtMillis = parts[2].toLongOrNull() ?: return null,
                retryAtMillis = parts[3].toLongOrNull() ?: return null
            )
        }
    }
}

sealed interface WindowStartAction {
    /** Pasar por las reglas del motor, que deciden si hay aviso o solo se muestra en la app. */
    data object Offer : WindowStartAction

    data class Defer(val deferral: DeferredWindow) : WindowStartAction

    /** Aplazado y todavía sin llegar su hora. */
    data object Wait : WindowStartAction

    /** Ya no tiene sentido recordarlo. */
    data object Skip : WindowStartAction
}

/**
 * Qué hacer cuando suena la alarma de una franja sensible. Si coincide con la reevaluación,
 * esta va primero y el recordatorio se aplaza UNA vez, sin gastar el del día. Es lógica pura.
 */
object WindowDeferral {

    const val RETRY_AFTER_REEVALUATION_MILLIS = 10L * 60L * 1000L

    /** Más tarde que esto ya no habla del comienzo de la franja. */
    const val MAX_DELAY_MILLIS = 30L * 60L * 1000L

    // Distingue la alarma aplazada que llega tarde de la alarma normal del día siguiente.
    private const val SAME_OCCURRENCE_MILLIS = 12L * 60L * 60L * 1000L

    fun decide(
        item: DayPlanItem?,
        settings: JitaiExperimentalSettings,
        deferral: DeferredWindow?,
        alreadyPromptedToday: Boolean,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WindowStartAction {
        if (item == null || !item.isVulnerableWindow || item.completed || alreadyPromptedToday) {
            return WindowStartAction.Skip
        }
        val current = deferral?.takeIf {
            it.belongsTo(item) && nowMillis - it.originalAtMillis in 0 until SAME_OCCURRENCE_MILLIS
        }
        if (current != null) {
            return when {
                !isTimely(current, nowMillis, zoneId) -> WindowStartAction.Skip
                nowMillis < current.retryAtMillis -> WindowStartAction.Wait
                else -> WindowStartAction.Offer
            }
        }
        return deferralFor(item, settings, nowMillis, zoneId)
            ?.let { WindowStartAction.Defer(it) }
            ?: WindowStartAction.Offer
    }

    fun isTimely(
        deferral: DeferredWindow,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean =
        nowMillis - deferral.originalAtMillis in 0..MAX_DELAY_MILLIS &&
            localDate(nowMillis, zoneId) == localDate(deferral.originalAtMillis, zoneId)

    private fun deferralFor(
        item: DayPlanItem,
        settings: JitaiExperimentalSettings,
        nowMillis: Long,
        zoneId: ZoneId
    ): DeferredWindow? {
        // Si el aviso no iba a salir de todos modos, no hay nada que aplazar.
        if (!JitaiEngine.canDispatchNotification(nowMillis, settings, zoneId).first) return null
        if (!JitaiEngine.overlapsReevaluation(nowMillis, settings)) return null

        val deferral = DeferredWindow(
            planItemId = item.id,
            windowKey = PromptLedger.windowKey(item.id, item.timeLabel),
            originalAtMillis = nowMillis,
            retryAtMillis = maxOf(nowMillis, settings.reevalDueAtMillis) + RETRY_AFTER_REEVALUATION_MILLIS
        )
        // Aplazar hasta el silencio o hasta mañana sería perderlo: mejor enseñarlo ya en la app.
        val landsInQuietHours = JitaiEngine.isWithinQuietHours(
            deferral.retryAtMillis,
            settings.quietHoursStartHour,
            settings.quietHoursEndHour,
            zoneId
        )
        return deferral.takeIf { !landsInQuietHours && isTimely(it, it.retryAtMillis, zoneId) }
    }

    private fun localDate(millis: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
}
