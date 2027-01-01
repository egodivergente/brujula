package es.brujula.jitai.core.jitai

import es.brujula.jitai.core.model.CompassBearingState
import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.DayTimeBlock
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.JitaiTriggerSource
import es.brujula.jitai.core.model.PersonalZone
import es.brujula.jitai.core.model.ZoneCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class JitaiEngineTest {

    private val utc = ZoneOffset.UTC
    private val settings = JitaiExperimentalSettings()

    private fun at(hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 3, 10, hour, minute).toInstant(utc).toEpochMilli()

    private val noon = at(12)

    private fun checkIn(
        mood: Int = 7,
        craving: Int = 2,
        sexualDesire: Int = 4,
        perceivedControl: Int = 8,
        availableForSupport: Boolean = true,
        isDriving: Boolean = false,
        isReevaluation: Boolean = false
    ) = EmaCheckIn(
        timestampMillis = noon,
        mood = mood,
        craving = craving,
        sexualDesire = sexualDesire,
        perceivedControl = perceivedControl,
        availableForSupport = availableForSupport,
        isDriving = isDriving,
        isReevaluation = isReevaluation
    )

    private fun zone(category: ZoneCategory, reminder: String = "") = PersonalZone(
        id = 1,
        name = "Lugar de prueba",
        category = category,
        relativeX = 0f,
        relativeY = 0f,
        anchorReminder = reminder
    )

    private val planB = DayPlanItem(
        id = 7,
        title = "Si me desvelo",
        timeBlock = DayTimeBlock.LATE_NIGHT,
        timeLabel = "01:30",
        isVulnerableWindow = true,
        chosenAlternative = "Ducha templada y escribir a un amigo"
    )

    // --- Check-in -------------------------------------------------------------------------

    @Test
    fun `impulso alto con disponibilidad ofrece pausa o enfermera y reevaluacion a los 20 min`() {
        val outcome = JitaiEngine.evaluateCheckIn(checkIn(craving = 8), settings, null, noon)

        assertEquals(JitaiActionKind.CHOOSE_COPING_OR_HUMAN, outcome.decision.actionKind)
        assertEquals(JitaiTriggerSource.EMA_COMPLETED, outcome.decision.triggerSource)
        assertTrue(outcome.scheduleReevalIn20Min)
        assertFalse(outcome.shouldSendNotification)
    }

    @Test
    fun `poco margen por si solo tambien activa la regla`() {
        val outcome = JitaiEngine.evaluateCheckIn(checkIn(craving = 1, perceivedControl = 3), settings, null, noon)

        assertEquals(JitaiActionKind.CHOOSE_COPING_OR_HUMAN, outcome.decision.actionKind)
    }

    @Test
    fun `los umbrales son inclusivos y siguen la configuracion`() {
        val custom = settings.copy(cravingThreshold = 9, controlThreshold = 1)

        assertEquals(
            JitaiActionKind.CHOOSE_COPING_OR_HUMAN,
            JitaiEngine.evaluateCheckIn(checkIn(craving = 9), custom, null, noon).decision.actionKind
        )
        assertEquals(
            JitaiActionKind.OFFER_PLANNED_ALTERNATIVE,
            JitaiEngine.evaluateCheckIn(checkIn(craving = 8, perceivedControl = 2), custom, null, noon).decision.actionKind
        )
    }

    @Test
    fun `si conduce se guarda en silencio y no se reevalua`() {
        val outcome = JitaiEngine.evaluateCheckIn(checkIn(craving = 9, isDriving = true), settings, null, noon)

        assertEquals(JitaiActionKind.SUPPRESSED_BY_RULE, outcome.decision.actionKind)
        assertTrue(outcome.decision.explanation.contains("Conduce"))
        assertFalse(outcome.scheduleReevalIn20Min)
        assertFalse(outcome.shouldSendNotification)
    }

    @Test
    fun `si no esta disponible se respeta su espacio`() {
        val outcome = JitaiEngine.evaluateCheckIn(checkIn(craving = 9, availableForSupport = false), settings, null, noon)

        assertEquals(JitaiActionKind.SUPPRESSED_BY_RULE, outcome.decision.actionKind)
        assertFalse(outcome.scheduleReevalIn20Min)
    }

    @Test
    fun `si tras la pausa sigue intenso se pone por delante el apoyo humano y no se encadena otra reevaluacion`() {
        val outcome = JitaiEngine.evaluateCheckIn(checkIn(craving = 9, isReevaluation = true), settings, null, noon)

        assertEquals(JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT, outcome.decision.actionKind)
        assertEquals(JitaiTriggerSource.TWENTY_MIN_REEVAL, outcome.decision.triggerSource)
        assertFalse(outcome.scheduleReevalIn20Min)
        assertFalse(outcome.shouldSendNotification)
    }

    @Test
    fun `el segundo escalon tambien salta por poco margen`() {
        val outcome = JitaiEngine.evaluateCheckIn(
            checkIn(craving = 2, perceivedControl = 2, isReevaluation = true),
            settings,
            null,
            noon
        )

        assertEquals(JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT, outcome.decision.actionKind)
    }

    @Test
    fun `una reevaluacion conduciendo se guarda en silencio como cualquier otra`() {
        val outcome = JitaiEngine.evaluateCheckIn(
            checkIn(craving = 9, isDriving = true, isReevaluation = true),
            settings,
            null,
            noon
        )

        assertEquals(JitaiActionKind.SUPPRESSED_BY_RULE, outcome.decision.actionKind)
        assertFalse(outcome.scheduleReevalIn20Min)
    }

    @Test
    fun `la reevaluacion deja en la traza cuanto ha cambiado desde el registro que la origino`() {
        val origin = checkIn(craving = 8, perceivedControl = 3)
        val eased = JitaiEngine.evaluateCheckIn(
            checkIn(craving = 3, perceivedControl = 7, isReevaluation = true), settings, null, noon, origin
        )
        val stillHigh = JitaiEngine.evaluateCheckIn(
            checkIn(craving = 9, perceivedControl = 2, isReevaluation = true), settings, null, noon, origin
        )

        assertTrue(eased.decision.ruleTrace, eased.decision.ruleTrace.contains("impulso 8→3"))
        assertTrue(eased.decision.ruleTrace, eased.decision.ruleTrace.contains("margen 3→7"))
        assertTrue(stillHigh.decision.ruleTrace, stillHigh.decision.ruleTrace.contains("impulso 8→9"))
    }

    @Test
    fun `un registro normal no arrastra comparaciones aunque se le pase un origen`() {
        val outcome = JitaiEngine.evaluateCheckIn(checkIn(craving = 5), settings, null, noon, checkIn(craving = 8))

        assertFalse(outcome.decision.ruleTrace.contains("desde el registro anterior"))
    }

    @Test
    fun `una reevaluacion que vuelve en calma se registra como reevaluacion`() {
        val calm = JitaiEngine.evaluateCheckIn(checkIn(isReevaluation = true), settings, null, noon)
        val middle = JitaiEngine.evaluateCheckIn(checkIn(craving = 5, isReevaluation = true), settings, null, noon)

        assertEquals(JitaiTriggerSource.TWENTY_MIN_REEVAL, calm.decision.triggerSource)
        assertEquals(JitaiTriggerSource.TWENTY_MIN_REEVAL, middle.decision.triggerSource)
    }

    @Test
    fun `momento intermedio recuerda la alternativa propia`() {
        val withPlan = JitaiEngine.evaluateCheckIn(checkIn(craving = 5), settings, planB, noon)
        val withoutPlan = JitaiEngine.evaluateCheckIn(checkIn(mood = 3), settings, null, noon)

        assertEquals(JitaiActionKind.OFFER_PLANNED_ALTERNATIVE, withPlan.decision.actionKind)
        assertEquals(planB.chosenAlternative, withPlan.decision.explanation)
        assertEquals(JitaiActionKind.OFFER_PLANNED_ALTERNATIVE, withoutPlan.decision.actionKind)
        assertTrue(withoutPlan.decision.explanation.isNotBlank())
    }

    @Test
    fun `dentro del margen habitual no hace nada`() {
        val outcome = JitaiEngine.evaluateCheckIn(checkIn(), settings, planB, noon)

        assertEquals(JitaiActionKind.NONE, outcome.decision.actionKind)
        assertEquals("Rumbo en calma", outcome.decision.headline)
    }

    @Test
    fun `deseo alto con todo en calma no activa nada`() {
        val outcome = JitaiEngine.evaluateCheckIn(checkIn(sexualDesire = 10), settings, null, noon)

        assertEquals(JitaiActionKind.NONE, outcome.decision.actionKind)
        assertFalse(outcome.shouldSendNotification)
    }

    @Test
    fun `deseo alto no tapa un animo bajo`() {
        val outcome = JitaiEngine.evaluateCheckIn(
            checkIn(mood = 2, craving = 6, sexualDesire = 8),
            settings,
            planB,
            noon
        )

        assertEquals(JitaiActionKind.OFFER_PLANNED_ALTERNATIVE, outcome.decision.actionKind)
    }

    @Test
    fun `el deseo sexual nunca cambia la accion elegida`() {
        val levels = 0..10
        for (mood in levels) for (craving in levels) for (control in levels)
            for (available in listOf(true, false)) for (driving in listOf(true, false)) {
                val base = JitaiEngine.evaluateCheckIn(
                    checkIn(mood, craving, 0, control, available, driving), settings, planB, noon
                )
                for (desire in levels) {
                    val other = JitaiEngine.evaluateCheckIn(
                        checkIn(mood, craving, desire, control, available, driving), settings, planB, noon
                    )
                    assertEquals(
                        "ánimo $mood, impulso $craving, margen $control, deseo $desire",
                        base.decision.actionKind,
                        other.decision.actionKind
                    )
                    assertEquals(base.scheduleReevalIn20Min, other.scheduleReevalIn20Min)
                }
            }
    }

    @Test
    fun `el deseo sexual tampoco cambia la respuesta a una reevaluacion`() {
        val levels = 0..10
        val origin = checkIn(craving = 8, perceivedControl = 3)
        for (mood in levels) for (craving in levels) for (control in levels)
            for (available in listOf(true, false)) for (driving in listOf(true, false)) {
                val base = JitaiEngine.evaluateCheckIn(
                    checkIn(mood, craving, 0, control, available, driving, isReevaluation = true),
                    settings, planB, noon, origin
                )
                for (desire in levels) {
                    val other = JitaiEngine.evaluateCheckIn(
                        checkIn(mood, craving, desire, control, available, driving, isReevaluation = true),
                        settings, planB, noon, origin.copy(sexualDesire = 10 - desire)
                    )
                    assertEquals(
                        "ánimo $mood, impulso $craving, margen $control, deseo $desire",
                        base.decision.actionKind,
                        other.decision.actionKind
                    )
                    assertFalse(other.scheduleReevalIn20Min)
                }
            }
    }

    @Test
    fun `un check-in nunca lanza una notificacion`() {
        val levels = 0..10 step 2
        for (mood in levels) for (craving in levels) for (desire in levels) for (control in levels) {
            val outcome = JitaiEngine.evaluateCheckIn(checkIn(mood, craving, desire, control), settings, planB, noon)
            assertFalse(outcome.shouldSendNotification)
            assertFalse(outcome.decision.wasNotified)
        }
    }

    // --- Horas de silencio y límites --------------------------------------------------------

    @Test
    fun `franja de silencio nocturna cruza la medianoche`() {
        assertTrue(JitaiEngine.isWithinQuietHours(at(23, 30), 23, 8, utc))
        assertTrue(JitaiEngine.isWithinQuietHours(at(0), 23, 8, utc))
        assertTrue(JitaiEngine.isWithinQuietHours(at(7, 59), 23, 8, utc))
        assertFalse(JitaiEngine.isWithinQuietHours(at(8), 23, 8, utc))
        assertFalse(JitaiEngine.isWithinQuietHours(at(22, 59), 23, 8, utc))
    }

    @Test
    fun `franja de silencio dentro del mismo dia`() {
        assertTrue(JitaiEngine.isWithinQuietHours(at(14), 13, 15, utc))
        assertFalse(JitaiEngine.isWithinQuietHours(at(15), 13, 15, utc))
        assertFalse(JitaiEngine.isWithinQuietHours(at(12, 59), 13, 15, utc))
    }

    @Test
    fun `inicio igual a fin desactiva el silencio`() {
        assertFalse(JitaiEngine.isWithinQuietHours(at(3), 8, 8, utc))
    }

    @Test
    fun `avisos permitidos a mediodia con la configuracion inicial`() {
        val (allowed, reason) = JitaiEngine.canDispatchNotification(noon, settings, utc)

        assertTrue(allowed)
        assertNull(reason)
    }

    @Test
    fun `avisos desactivados por la persona`() {
        val (allowed, reason) = JitaiEngine.canDispatchNotification(noon, settings.copy(notificationsEnabled = false), utc)

        assertFalse(allowed)
        assertEquals("Avisos desactivados", reason)
    }

    @Test
    fun `pausa de cuatro horas tras posponer`() {
        val paused = settings.copy(pausedUntilMillis = noon + 90 * 60_000L)
        val (allowed, reason) = JitaiEngine.canDispatchNotification(noon, paused, utc)

        assertFalse(allowed)
        assertTrue(reason!!.contains("90 min"))
        assertTrue(JitaiEngine.canDispatchNotification(noon + 91 * 60_000L, paused, utc).first)
    }

    @Test
    fun `horas de silencio bloquean el aviso`() {
        val (allowed, reason) = JitaiEngine.canDispatchNotification(at(2), settings, utc)

        assertFalse(allowed)
        assertEquals("Horas de silencio", reason)
    }

    @Test
    fun `nunca mas de dos avisos al dia aunque se configure mas`() {
        val generous = settings.copy(maxDailyNotifications = 5)

        assertTrue(JitaiEngine.canDispatchNotification(noon, generous.copy(notificationsSentToday = 1), utc).first)
        assertFalse(JitaiEngine.canDispatchNotification(noon, generous.copy(notificationsSentToday = 2), utc).first)
        assertFalse(JitaiEngine.canDispatchNotification(noon, settings.copy(maxDailyNotifications = 1, notificationsSentToday = 1), utc).first)
    }

    // --- Reevaluación a los 20 minutos y caducidad ---------------------------------------------

    @Test
    fun `a los 20 minutos invita a volver a sentir y avisa si se puede`() {
        val outcome = JitaiEngine.evaluateReevaluationDue(settings, noon, utc)

        assertEquals(JitaiActionKind.INVITE_CRAVING_REEVALUATION, outcome.decision.actionKind)
        assertEquals(JitaiTriggerSource.TWENTY_MIN_REEVAL, outcome.decision.triggerSource)
        assertTrue(outcome.shouldSendNotification)
        assertTrue(outcome.decision.wasNotified)
        assertFalse(outcome.scheduleReevalIn20Min)
    }

    @Test
    fun `la invitacion a volver a sentir respeta silencio pausa y tope pero queda en la app`() {
        val blocked = listOf(
            JitaiEngine.evaluateReevaluationDue(settings, at(1), utc),
            JitaiEngine.evaluateReevaluationDue(settings.copy(pausedUntilMillis = noon + 60_000L), noon, utc),
            JitaiEngine.evaluateReevaluationDue(settings.copy(notificationsSentToday = 2), noon, utc),
            JitaiEngine.evaluateReevaluationDue(settings.copy(notificationsEnabled = false), noon, utc)
        )

        blocked.forEach { outcome ->
            assertEquals(JitaiActionKind.INVITE_CRAVING_REEVALUATION, outcome.decision.actionKind)
            assertFalse(outcome.shouldSendNotification)
            assertFalse(outcome.decision.wasNotified)
            assertTrue(outcome.decision.ruleTrace, outcome.decision.ruleTrace.contains("sin aviso"))
        }
    }

    @Test
    fun `la reevaluacion solo esta en curso un rato despues de vencer`() {
        val due = settings.copy(reevalDueAtMillis = noon)

        assertFalse(JitaiEngine.isReevaluationActive(settings, noon))
        assertFalse(JitaiEngine.isReevaluationActive(due, noon - 1))
        assertTrue(JitaiEngine.isReevaluationActive(due, noon))
        assertTrue(JitaiEngine.isReevaluationActive(due, noon + JitaiEngine.REEVALUATION_GRACE_MILLIS))
        assertFalse(JitaiEngine.isReevaluationActive(due, noon + JitaiEngine.REEVALUATION_GRACE_MILLIS + 1))
    }

    @Test
    fun `una sugerencia sin responder caduca a las tres horas`() {
        val pending = JitaiDecisionRecord(
            timestampMillis = noon,
            triggerSource = JitaiTriggerSource.EMA_COMPLETED,
            actionKind = JitaiActionKind.CHOOSE_COPING_OR_HUMAN,
            headline = "t",
            explanation = "e",
            ruleTrace = "r"
        )

        assertTrue(JitaiEngine.isSuggestionStillRelevant(pending, noon))
        assertTrue(JitaiEngine.isSuggestionStillRelevant(pending, noon + JitaiEngine.SUGGESTION_TTL_MILLIS))
        assertFalse(JitaiEngine.isSuggestionStillRelevant(pending, noon + JitaiEngine.SUGGESTION_TTL_MILLIS + 1))
        // Un reloj cambiado hacia atrás no resucita sugerencias «del futuro».
        assertFalse(JitaiEngine.isSuggestionStillRelevant(pending, noon - 1))
    }

    @Test
    fun `lo ya respondido y lo que no proponia nada no se ofrece en Inicio`() {
        val base = JitaiDecisionRecord(
            timestampMillis = noon,
            triggerSource = JitaiTriggerSource.EMA_COMPLETED,
            actionKind = JitaiActionKind.OFFER_PLANNED_ALTERNATIVE,
            headline = "t",
            explanation = "e",
            ruleTrace = "r"
        )

        listOf(
            base.copy(userResponse = JitaiDecisionRecord.RESPONSE_ACCEPTED),
            base.copy(userResponse = JitaiDecisionRecord.RESPONSE_SNOOZED_4H),
            base.copy(userResponse = JitaiDecisionRecord.RESPONSE_DISMISSED),
            base.copy(actionKind = JitaiActionKind.NONE),
            base.copy(actionKind = JitaiActionKind.SUPPRESSED_BY_RULE)
        ).forEach { assertFalse(it.toString(), JitaiEngine.isSuggestionStillRelevant(it, noon)) }
        assertTrue(JitaiEngine.isSuggestionStillRelevant(base, noon))
    }

    // --- Zonas -----------------------------------------------------------------------------

    @Test
    fun `espacio refugio no avisa`() {
        val outcome = JitaiEngine.evaluateZoneEntry(zone(ZoneCategory.GREEN), settings, noon, utc)

        assertEquals(JitaiActionKind.NONE, outcome.decision.actionKind)
        assertFalse(outcome.shouldSendNotification)
    }

    @Test
    fun `zona sensible invita a un check-in neutro sin inferir consumo`() {
        for (category in listOf(ZoneCategory.YELLOW, ZoneCategory.RED)) {
            val outcome = JitaiEngine.evaluateZoneEntry(zone(category), settings, noon, utc)

            assertEquals(JitaiActionKind.INVITE_NEUTRAL_CHECKIN, outcome.decision.actionKind)
            assertTrue(outcome.shouldSendNotification)
            assertTrue(outcome.decision.wasNotified)
            assertTrue(outcome.decision.ruleTrace.contains("sin inferir consumo"))
        }
    }

    @Test
    fun `zona sensible respeta las horas de silencio`() {
        val outcome = JitaiEngine.evaluateZoneEntry(zone(ZoneCategory.RED), settings, at(1), utc)

        assertEquals(JitaiActionKind.SUPPRESSED_BY_RULE, outcome.decision.actionKind)
        assertFalse(outcome.shouldSendNotification)
        assertTrue(outcome.decision.explanation.contains("Horas de silencio"))
    }

    @Test
    fun `zona usa el recordatorio propio si existe`() {
        val outcome = JitaiEngine.evaluateZoneEntry(zone(ZoneCategory.YELLOW, "Respiro y miro la hora"), settings, noon, utc)

        assertEquals("Respiro y miro la hora", outcome.decision.explanation)
    }

    // --- Momentos sensibles del día ----------------------------------------------------------

    @Test
    fun `momento sensible planificado avisa si se puede`() {
        val outcome = JitaiEngine.evaluateVulnerableWindowStart(planB, settings, noon, utc)

        assertEquals(JitaiTriggerSource.VULNERABLE_SLOT, outcome.decision.triggerSource)
        assertEquals(JitaiActionKind.OFFER_PLANNED_ALTERNATIVE, outcome.decision.actionKind)
        assertTrue(outcome.shouldSendNotification)
    }

    @Test
    fun `momento sensible bloqueado se muestra sin notificacion`() {
        val outcome = JitaiEngine.evaluateVulnerableWindowStart(planB, settings, at(1, 30), utc)

        assertEquals(JitaiActionKind.OFFER_PLANNED_ALTERNATIVE, outcome.decision.actionKind)
        assertFalse(outcome.shouldSendNotification)
        assertFalse(outcome.decision.wasNotified)
        assertTrue(outcome.decision.ruleTrace.contains("sin push"))
    }

    @Test
    fun `plan B abierto a mano se muestra sin aviso y sin gastar el tope`() {
        val outcome = JitaiEngine.evaluateVulnerableWindowStart(planB, settings, noon, utc, requestedInApp = true)

        assertEquals(JitaiTriggerSource.MANUAL_REQUEST, outcome.decision.triggerSource)
        assertEquals(JitaiActionKind.OFFER_PLANNED_ALTERNATIVE, outcome.decision.actionKind)
        assertEquals(planB.chosenAlternative, outcome.decision.explanation)
        assertFalse(outcome.shouldSendNotification)
        assertFalse(outcome.decision.wasNotified)
    }

    @Test
    fun `momento sensible sin alternativa escrita usa un texto amable`() {
        val outcome = JitaiEngine.evaluateVulnerableWindowStart(planB.copy(chosenAlternative = " "), settings, noon, utc)

        assertTrue(outcome.decision.explanation.isNotBlank())
    }

    @Test
    fun `reevaluacion coincidente tiene prioridad sobre zona y franja`() {
        val scheduled = settings.copy(reevalDueAtMillis = noon)
        assertFalse(JitaiEngine.evaluateZoneEntry(zone(ZoneCategory.RED), scheduled, noon, utc).shouldSendNotification)
        assertFalse(JitaiEngine.evaluateVulnerableWindowStart(planB, scheduled, noon, utc).shouldSendNotification)
        assertTrue(JitaiEngine.evaluateReevaluationDue(scheduled, noon, utc).shouldSendNotification)
        assertEquals(
            JitaiTriggerSource.MANUAL_REQUEST,
            JitaiEngine.evaluateVulnerableWindowStart(planB, scheduled, noon, utc, requestedInApp = true).decision.triggerSource
        )
    }

    @Test
    fun `reevaluacion futura o antigua no suprime un contexto separado`() {
        for (minute in listOf(-3L, 3L)) {
            val scheduled = settings.copy(reevalDueAtMillis = noon + minute * 60_000L)
            assertTrue(JitaiEngine.evaluateZoneEntry(zone(ZoneCategory.YELLOW), scheduled, noon, utc).shouldSendNotification)
            assertTrue(JitaiEngine.evaluateVulnerableWindowStart(planB, scheduled, noon, utc).shouldSendNotification)
        }
    }

    // --- Brújula ---------------------------------------------------------------------------

    @Test
    fun `brujula en calma sin datos`() {
        assertEquals(CompassBearingState.SERENE_HORIZON, JitaiEngine.deriveCompassBearingState(null, null, settings))
    }

    @Test
    fun `brujula refleja impulso intenso y momentos de atencion`() {
        assertEquals(CompassBearingState.INTENSE_SWELL, JitaiEngine.deriveCompassBearingState(checkIn(craving = 7), null, settings))
        assertEquals(CompassBearingState.INTENSE_SWELL, JitaiEngine.deriveCompassBearingState(checkIn(perceivedControl = 2), null, settings))
        assertEquals(CompassBearingState.ATTENTIVE_BREEZE, JitaiEngine.deriveCompassBearingState(checkIn(craving = 5), null, settings))
        assertEquals(CompassBearingState.ATTENTIVE_BREEZE, JitaiEngine.deriveCompassBearingState(checkIn(mood = 3), null, settings))
    }

    @Test
    fun `brujula muestra el deseo como pulso vital solo si lo demas esta en calma`() {
        assertEquals(CompassBearingState.VITAL_AUTONOMY, JitaiEngine.deriveCompassBearingState(checkIn(sexualDesire = 8), null, settings))
        assertEquals(CompassBearingState.ATTENTIVE_BREEZE, JitaiEngine.deriveCompassBearingState(checkIn(sexualDesire = 8, mood = 2), null, settings))
    }

    @Test
    fun `brujula tiene en cuenta la zona activa`() {
        assertEquals(CompassBearingState.ATTENTIVE_BREEZE, JitaiEngine.deriveCompassBearingState(null, zone(ZoneCategory.RED), settings))
        assertEquals(CompassBearingState.SERENE_HORIZON, JitaiEngine.deriveCompassBearingState(null, zone(ZoneCategory.GREEN), settings))
    }
}
