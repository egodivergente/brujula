package es.brujula.jitai.core.jitai

import es.brujula.jitai.core.model.CompassBearingState
import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.JitaiTriggerSource
import es.brujula.jitai.core.model.PersonalZone
import es.brujula.jitai.core.model.ZoneCategory
import java.time.Instant
import java.time.ZoneId

data class JitaiEvaluationOutcome(
    val decision: JitaiDecisionRecord,
    val shouldSendNotification: Boolean,
    val scheduleReevalIn20Min: Boolean
)

/**
 * Motor JITAI local, determinista y explicable.
 * Mensajes breves, serenos y libres de ruido cognitivo en momentos sensibles.
 */
object JitaiEngine {

    fun deriveCompassBearingState(
        latestCheckIn: EmaCheckIn?,
        activeZone: PersonalZone?,
        settings: JitaiExperimentalSettings
    ): CompassBearingState {
        if (latestCheckIn != null) {
            if (latestCheckIn.craving >= settings.cravingThreshold ||
                latestCheckIn.perceivedControl <= settings.controlThreshold
            ) {
                return CompassBearingState.INTENSE_SWELL
            }
            if (latestCheckIn.craving >= (settings.cravingThreshold - 2).coerceAtLeast(4) ||
                latestCheckIn.perceivedControl <= (settings.controlThreshold + 1) ||
                latestCheckIn.mood <= 3
            ) {
                return CompassBearingState.ATTENTIVE_BREEZE
            }
            if (latestCheckIn.sexualDesire >= 7 && latestCheckIn.craving < settings.cravingThreshold) {
                return CompassBearingState.VITAL_AUTONOMY
            }
        }
        if (activeZone != null && (activeZone.category == ZoneCategory.YELLOW || activeZone.category == ZoneCategory.RED)) {
            return CompassBearingState.ATTENTIVE_BREEZE
        }
        return CompassBearingState.SERENE_HORIZON
    }

    fun isWithinQuietHours(
        nowMillis: Long,
        startHour: Int,
        endHour: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (startHour == endHour) return false
        val hour = Instant.ofEpochMilli(nowMillis)
            .atZone(zoneId)
            .hour
        return if (startHour > endHour) {
            hour >= startHour || hour < endHour
        } else {
            hour in startHour until endHour
        }
    }

    fun canDispatchNotification(
        nowMillis: Long,
        settings: JitaiExperimentalSettings,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Boolean, String?> {
        if (!settings.notificationsEnabled) {
            return false to "Avisos desactivados"
        }
        if (nowMillis < settings.pausedUntilMillis) {
            val minsLeft = ((settings.pausedUntilMillis - nowMillis) / 60_000L).coerceAtLeast(1L)
            return false to "En pausa de 4 h (~${minsLeft} min)"
        }
        if (isWithinQuietHours(nowMillis, settings.quietHoursStartHour, settings.quietHoursEndHour, zoneId)) {
            return false to "Horas de silencio"
        }
        if (settings.notificationsSentToday >= settings.maxDailyNotifications.coerceAtMost(2)) {
            return false to "Límite diario de 2 avisos alcanzado"
        }
        return true to null
    }

    fun evaluateCheckIn(
        checkIn: EmaCheckIn,
        settings: JitaiExperimentalSettings,
        plannedAlternative: DayPlanItem?,
        nowMillis: Long = System.currentTimeMillis(),
        originCheckIn: EmaCheckIn? = null
    ): JitaiEvaluationOutcome {
        // En una reevaluación se anota cuánto ha cambiado desde el registro que la originó:
        // es el resultado proximal del JITAI y queda en la traza para revisarlo después.
        val changeTrace = if (checkIn.isReevaluation && originCheckIn != null) {
            " · desde el registro anterior: impulso ${originCheckIn.craving}→${checkIn.craving}, " +
                "margen ${originCheckIn.perceivedControl}→${checkIn.perceivedControl}."
        } else {
            ""
        }
        val highCraving = checkIn.craving >= settings.cravingThreshold
        val lowControl = checkIn.perceivedControl <= settings.controlThreshold
        val triggersExperimentalThreshold = highCraving || lowControl
        val triggerSource = if (checkIn.isReevaluation) {
            JitaiTriggerSource.TWENTY_MIN_REEVAL
        } else {
            JitaiTriggerSource.EMA_COMPLETED
        }

        if (triggersExperimentalThreshold && (checkIn.isDriving || !checkIn.availableForSupport)) {
            val decision = JitaiDecisionRecord(
                timestampMillis = nowMillis,
                triggerSource = triggerSource,
                actionKind = JitaiActionKind.SUPPRESSED_BY_RULE,
                headline = "Respetamos tu espacio",
                explanation = if (checkIn.isDriving) {
                    "Conduce con calma; cuando pares tendrás tus recursos a mano."
                } else {
                    "Guardado en silencio. La pestaña Calma sigue abierta si la necesitas."
                },
                ruleTrace = "v${settings.ruleVersion} experimental: impulso ${checkIn.craving}/10, margen ${checkIn.perceivedControl}/10 · omitido por conducción o no disponibilidad.$changeTrace"
            )
            return JitaiEvaluationOutcome(decision, shouldSendNotification = false, scheduleReevalIn20Min = false)
        }

        if (triggersExperimentalThreshold && checkIn.isReevaluation) {
            // Segundo escalón: la pausa no ha bastado. No se repite lo mismo ni se programa
            // otra reevaluación; se pone por delante el apoyo de una persona.
            val decision = JitaiDecisionRecord(
                timestampMillis = nowMillis,
                triggerSource = triggerSource,
                actionKind = JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT,
                headline = "Sigue siendo intenso",
                explanation = "Lleva un rato sin aflojar. Contárselo a alguien suele ayudar más que aguantarlo a solas.",
                ruleTrace = "v${settings.ruleVersion} experimental: tras la pausa sigue impulso ${checkIn.craving}/10 (≥${settings.cravingThreshold}) o margen ${checkIn.perceivedControl}/10 (≤${settings.controlThreshold}) → primero apoyo humano, sin nueva reevaluación.$changeTrace"
            )
            return JitaiEvaluationOutcome(decision, shouldSendNotification = false, scheduleReevalIn20Min = false)
        }

        if (triggersExperimentalThreshold) {
            val decision = JitaiDecisionRecord(
                timestampMillis = nowMillis,
                triggerSource = triggerSource,
                actionKind = JitaiActionKind.CHOOSE_COPING_OR_HUMAN,
                headline = "No tienes que decidir deprisa",
                explanation = "¿Te apetece una pausa guiada de un minuto o hablar con tu enfermera?",
                ruleTrace = "v${settings.ruleVersion} experimental: impulso ${checkIn.craving}/10 (≥${settings.cravingThreshold}) o margen ${checkIn.perceivedControl}/10 (≤${settings.controlThreshold}) · disponible y sin conducir."
            )
            return JitaiEvaluationOutcome(
                decision = decision,
                shouldSendNotification = false,
                scheduleReevalIn20Min = true
            )
        }

        // El momento intermedio se evalúa antes que el deseo: un deseo alto no debe tapar
        // un ánimo bajo ni un impulso moderado (el deseo nunca suma ni resta a las reglas).
        if (checkIn.craving >= 4 || checkIn.mood <= 4) {
            val altText = plannedAlternative?.chosenAlternative
                ?: "Un minuto de respiración suave o cambiar de aire"
            val decision = JitaiDecisionRecord(
                timestampMillis = nowMillis,
                triggerSource = triggerSource,
                actionKind = JitaiActionKind.OFFER_PLANNED_ALTERNATIVE,
                headline = "Un gesto amable para ahora",
                explanation = altText,
                ruleTrace = "v${settings.ruleVersion}: momento intermedio → recordatorio suave de tu alternativa propia.$changeTrace"
            )
            return JitaiEvaluationOutcome(decision, shouldSendNotification = false, scheduleReevalIn20Min = false)
        }

        if (checkIn.sexualDesire >= 7) {
            val decision = JitaiDecisionRecord(
                timestampMillis = nowMillis,
                triggerSource = triggerSource,
                actionKind = JitaiActionKind.NONE,
                headline = "Tu pulso vital está en calma",
                explanation = "El deseo es natural y no activa alertas.",
                ruleTrace = "v${settings.ruleVersion}: deseo sexual valorado de forma independiente sin activar avisos.$changeTrace"
            )
            return JitaiEvaluationOutcome(decision, shouldSendNotification = false, scheduleReevalIn20Min = false)
        }

        val decision = JitaiDecisionRecord(
            timestampMillis = nowMillis,
            triggerSource = triggerSource,
            actionKind = JitaiActionKind.NONE,
            headline = "Rumbo en calma",
            explanation = "Guardado suavemente en tu brújula.",
            ruleTrace = "v${settings.ruleVersion}: dentro de tu margen habitual.$changeTrace"
        )
        return JitaiEvaluationOutcome(decision, shouldSendNotification = false, scheduleReevalIn20Min = false)
    }

    /**
     * Han pasado los 20 minutos desde un impulso alto. La invitación a «volver a sentir» se
     * muestra siempre dentro de la app; el aviso fuera de ella respeta los mismos límites
     * que cualquier otro (silencio, pausa de 4 h y tope diario).
     */
    fun evaluateReevaluationDue(
        settings: JitaiExperimentalSettings,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): JitaiEvaluationOutcome {
        val (canNotify, blockReason) = canDispatchNotification(nowMillis, settings, zoneId)
        val decision = JitaiDecisionRecord(
            timestampMillis = nowMillis,
            triggerSource = JitaiTriggerSource.TWENTY_MIN_REEVAL,
            actionKind = JitaiActionKind.INVITE_CRAVING_REEVALUATION,
            headline = "Han pasado unos minutos",
            explanation = "¿Cómo se siente el cuerpo ahora?",
            ruleTrace = if (canNotify) {
                "v${settings.ruleVersion}: 20 min tras un impulso alto → invitación a volver a sentir (una sola vez)."
            } else {
                "v${settings.ruleVersion}: 20 min tras un impulso alto → mostrado sin aviso ($blockReason)."
            },
            wasNotified = canNotify
        )
        return JitaiEvaluationOutcome(decision, shouldSendNotification = canNotify, scheduleReevalIn20Min = false)
    }

    /**
     * Una sugerencia «justo a tiempo» caduca: pasadas [SUGGESTION_TTL_MILLIS] deja de ofrecerse
     * en Inicio aunque nadie la haya respondido.
     */
    fun isSuggestionStillRelevant(decision: JitaiDecisionRecord, nowMillis: Long): Boolean {
        if (decision.userResponse != JitaiDecisionRecord.RESPONSE_PENDING) return false
        if (decision.actionKind == JitaiActionKind.NONE ||
            decision.actionKind == JitaiActionKind.SUPPRESSED_BY_RULE
        ) {
            return false
        }
        return nowMillis - decision.timestampMillis in 0..SUGGESTION_TTL_MILLIS
    }

    const val SUGGESTION_TTL_MILLIS = 3L * 60L * 60L * 1000L

    /**
     * La reevaluación está «en curso» desde que vencen los 20 minutos y durante un margen
     * razonable. Después ya no se pregunta por aquella ola: sería otro momento distinto.
     */
    fun isReevaluationActive(settings: JitaiExperimentalSettings, nowMillis: Long): Boolean {
        val dueAt = settings.reevalDueAtMillis
        return dueAt in 1..nowMillis && nowMillis - dueAt <= REEVALUATION_GRACE_MILLIS
    }

    const val REEVALUATION_GRACE_MILLIS = 70L * 60L * 1000L

    // Reserva el aviso para la reevaluación recién vencida o a punto de vencer.
    // Una franja o una zona no deben competir con ese aviso de apoyo.
    private fun contextPromptBlockReason(
        nowMillis: Long,
        settings: JitaiExperimentalSettings,
        zoneId: ZoneId
    ): String? {
        val (canNotify, blockReason) = canDispatchNotification(nowMillis, settings, zoneId)
        if (!canNotify) return blockReason
        return if (overlapsReevaluation(nowMillis, settings)) "prioridad a la reevaluación" else null
    }

    fun overlapsReevaluation(nowMillis: Long, settings: JitaiExperimentalSettings): Boolean {
        val due = settings.reevalDueAtMillis
        val overlap = 2L * 60L * 1000L
        return due > 0L && due >= nowMillis - overlap && due <= nowMillis + overlap
    }

    /** Deja constancia en «Por qué» de que la franja ha cedido el paso; no pide nada. */
    fun deferredWindowRecord(
        planItem: DayPlanItem,
        settings: JitaiExperimentalSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): JitaiDecisionRecord = JitaiDecisionRecord(
        timestampMillis = nowMillis,
        triggerSource = JitaiTriggerSource.VULNERABLE_SLOT,
        actionKind = JitaiActionKind.SUPPRESSED_BY_RULE,
        headline = planItem.title,
        explanation = "Primero, cómo sigue la ola. Este recordatorio puede esperar unos minutos.",
        ruleTrace = "v${settings.ruleVersion}: momento sensible planificado · aplazado una sola vez (prioridad a la reevaluación)."
    )

    fun evaluateZoneEntry(
        zone: PersonalZone,
        settings: JitaiExperimentalSettings,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): JitaiEvaluationOutcome {
        if (zone.category == ZoneCategory.GREEN) {
            val decision = JitaiDecisionRecord(
                timestampMillis = nowMillis,
                triggerSource = JitaiTriggerSource.ZONE_ENTRY,
                actionKind = JitaiActionKind.NONE,
                headline = "En ${zone.name}",
                explanation = zone.anchorReminder.ifBlank { "Un espacio que te sienta bien." },
                ruleTrace = "v${settings.ruleVersion}: espacio refugio · sin aviso."
            )
            return JitaiEvaluationOutcome(decision, shouldSendNotification = false, scheduleReevalIn20Min = false)
        }

        val blockReason = contextPromptBlockReason(nowMillis, settings, zoneId)
        if (blockReason != null) {
            val decision = JitaiDecisionRecord(
                timestampMillis = nowMillis,
                triggerSource = JitaiTriggerSource.ZONE_ENTRY,
                actionKind = JitaiActionKind.SUPPRESSED_BY_RULE,
                headline = "Cerca de ${zone.name}",
                explanation = "Sin avisos externos ahora ($blockReason).",
                ruleTrace = "v${settings.ruleVersion}: zona ${zone.category.shortBadge.lowercase()} · aviso omitido ($blockReason) · sin inferir consumo."
            )
            return JitaiEvaluationOutcome(decision, shouldSendNotification = false, scheduleReevalIn20Min = false)
        }

        val decision = JitaiDecisionRecord(
            timestampMillis = nowMillis,
            triggerSource = JitaiTriggerSource.ZONE_ENTRY,
            actionKind = JitaiActionKind.INVITE_NEUTRAL_CHECKIN,
            headline = "Un segundo para escucharte",
            explanation = zone.anchorReminder.ifBlank { "¿Cómo te encuentras en este momento?" },
            ruleTrace = "v${settings.ruleVersion}: zona ${zone.category.shortBadge.lowercase()} → invitación neutra a check-in sin inferir consumo.",
            wasNotified = true
        )
        return JitaiEvaluationOutcome(decision, shouldSendNotification = true, scheduleReevalIn20Min = false)
    }

    fun evaluateVulnerableWindowStart(
        planItem: DayPlanItem,
        settings: JitaiExperimentalSettings,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        requestedInApp: Boolean = false
    ): JitaiEvaluationOutcome {
        if (requestedInApp) {
            // La persona lo ha abierto a mano desde «Mi día»: ya lo tiene delante, así que
            // ni se le manda un aviso ni se gasta uno de los del día. El aviso de verdad
            // es el de la hora de la franja.
            val decision = JitaiDecisionRecord(
                timestampMillis = nowMillis,
                triggerSource = JitaiTriggerSource.MANUAL_REQUEST,
                actionKind = JitaiActionKind.OFFER_PLANNED_ALTERNATIVE,
                headline = planItem.title,
                explanation = planItem.chosenAlternative.ifBlank { "Respira suave y elige con calma." },
                ruleTrace = "v${settings.ruleVersion}: plan B abierto a mano desde Mi día → mostrado en la app, sin aviso."
            )
            return JitaiEvaluationOutcome(decision, shouldSendNotification = false, scheduleReevalIn20Min = false)
        }

        val blockReason = contextPromptBlockReason(nowMillis, settings, zoneId)
        val canNotify = blockReason == null
        val decision = JitaiDecisionRecord(
            timestampMillis = nowMillis,
            triggerSource = JitaiTriggerSource.VULNERABLE_SLOT,
            actionKind = JitaiActionKind.OFFER_PLANNED_ALTERNATIVE,
            headline = planItem.title,
            explanation = planItem.chosenAlternative.ifBlank { "Respira suave y elige con calma." },
            ruleTrace = if (canNotify) {
                "v${settings.ruleVersion}: momento sensible planificado → recordatorio suave."
            } else {
                "v${settings.ruleVersion}: mostrado sin push ($blockReason)."
            },
            wasNotified = canNotify
        )
        return JitaiEvaluationOutcome(decision, shouldSendNotification = canNotify, scheduleReevalIn20Min = false)
    }
}
