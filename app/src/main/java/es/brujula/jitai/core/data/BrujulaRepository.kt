package es.brujula.jitai.core.data

import es.brujula.jitai.core.database.BrujulaDao
import es.brujula.jitai.core.database.CopingSessionLogEntity
import es.brujula.jitai.core.database.MilestoneReflectionEntity
import es.brujula.jitai.core.database.seedInitialDataIfEmpty
import es.brujula.jitai.core.database.toEntity
import es.brujula.jitai.core.datastore.PreferencesRepository
import es.brujula.jitai.core.jitai.BrujulaNotifier
import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.jitai.ProximalOutcomes
import es.brujula.jitai.core.jitai.schedule.JitaiSchedulePlanner
import es.brujula.jitai.core.jitai.schedule.TriggerKind
import es.brujula.jitai.core.jitai.schedule.TriggerScheduler
import es.brujula.jitai.core.jitai.schedule.WindowDeferral
import es.brujula.jitai.core.jitai.schedule.WindowStartAction
import es.brujula.jitai.core.location.LocalGpsSnapshot
import es.brujula.jitai.core.location.LocalZoneMonitor
import es.brujula.jitai.core.model.CopingSessionLog
import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.MilestoneReflection
import es.brujula.jitai.core.model.NoticeRating
import es.brujula.jitai.core.model.NurseNavigatorProfile
import es.brujula.jitai.core.model.PersonalZone
import es.brujula.jitai.core.model.PrivateMilestoneBadge
import es.brujula.jitai.core.model.ProgramGoalType
import es.brujula.jitai.core.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

class BrujulaRepository(
    private val dao: BrujulaDao,
    private val prefs: PreferencesRepository,
    private val notifier: BrujulaNotifier,
    private val zoneMonitor: LocalZoneMonitor,
    private val scheduler: TriggerScheduler,
    private val deleteSummaryFile: () -> Unit
) {
    private val scheduleMutex = Mutex()
    private val windowMutex = Mutex()
    private var lastKnownPlanItemIds: Set<Long> = emptySet()

    val settingsFlow: Flow<JitaiExperimentalSettings> = prefs.settingsFlow
    val nurseProfileFlow: Flow<NurseNavigatorProfile> = prefs.nurseProfileFlow

    val checkInsFlow: Flow<List<EmaCheckIn>> = dao.observeCheckIns()
        .map { list -> list.map { it.toDomain() } }

    val zonesFlow: Flow<List<PersonalZone>> = dao.observeZones()
        .map { list -> list.map { it.toDomain() } }

    val dayPlanFlow: Flow<List<DayPlanItem>> = dao.observeDayPlan()
        .map { list -> list.map { it.toDomain() } }

    val copingSessionsFlow: Flow<List<CopingSessionLog>> = dao.observeCopingSessions()
        .map { list -> list.map { it.toDomain() } }

    val milestonesFlow: Flow<List<MilestoneReflection>> = dao.observeMilestoneReflections()
        .map { list -> list.map { it.toDomain() } }

    val jitaiDecisionsFlow: Flow<List<JitaiDecisionRecord>> = dao.observeJitaiDecisions()
        .map { list -> list.map { it.toDomain() } }

    /** Todos los avisos que sonaron, sin el tope del registro de decisiones. */
    val notifiedDecisionsFlow: Flow<List<JitaiDecisionRecord>> = dao.observeNotifiedDecisions()
        .map { list -> list.map { it.toDomain() } }

    /**
     * Lo único de lo que dependen las alarmas. Mientras la app está viva, cada cambio aquí
     * las vuelve a calcular (ver `BrujulaApp`), así que ninguna pantalla tiene que acordarse.
     */
    val scheduleInputsFlow: Flow<ScheduleInputs> = combine(settingsFlow, dayPlanFlow) { settings, plan ->
        ScheduleInputs(
            notificationsEnabled = settings.notificationsEnabled,
            reevalDueAtMillis = settings.reevalDueAtMillis,
            vulnerableWindows = plan
                .filter { it.isVulnerableWindow }
                .map { Triple(it.id, it.timeLabel, it.completed) }
        )
    }.distinctUntilChanged()

    suspend fun submitCheckIn(rawCheckIn: EmaCheckIn): JitaiDecisionRecord {
        val settings = settingsFlow.first()
        // Si hay una reevaluación en curso, este registro ES la reevaluación, llegue desde
        // el aviso, desde Inicio o desde la pestaña.
        val checkIn = if (!rawCheckIn.isReevaluation &&
            JitaiEngine.isReevaluationActive(settings, rawCheckIn.timestampMillis)
        ) {
            rawCheckIn.copy(isReevaluation = true)
        } else {
            rawCheckIn
        }
        val origin = if (checkIn.isReevaluation) {
            ProximalOutcomes.findOrigin(checkInsFlow.first(), checkIn.timestampMillis)
        } else {
            null
        }

        dao.insertCheckIn(checkIn.toEntity())
        val planItems = dayPlanFlow.first()
        val chosenAlt = planItems.firstOrNull { it.isVulnerableWindow && !it.completed }
            ?: planItems.firstOrNull { !it.completed }

        val outcome = JitaiEngine.evaluateCheckIn(
            checkIn = checkIn,
            settings = settings,
            plannedAlternative = chosenAlt,
            originCheckIn = origin
        )

        if (outcome.scheduleReevalIn20Min) {
            prefs.scheduleTwentyMinuteReevaluation(checkIn.timestampMillis)
        } else if (checkIn.isReevaluation) {
            prefs.clearTwentyMinuteReevaluation()
        }
        if (checkIn.isReevaluation) {
            dao.resolvePendingDecisionsOfKind(
                JitaiActionKind.INVITE_CRAVING_REEVALUATION.name,
                JitaiDecisionRecord.RESPONSE_ACCEPTED
            )
            notifier.cancelCurrentPrompt()
        }

        val id = dao.insertJitaiDecision(outcome.decision.toEntity())
        return outcome.decision.copy(id = id)
    }

    suspend fun registerZoneContext(zone: PersonalZone?): JitaiDecisionRecord? {
        prefs.setActiveZoneId(zone?.id)
        if (zone == null) return null

        val settings = settingsFlow.first()
        val outcome = JitaiEngine.evaluateZoneEntry(zone, settings)
        var sentPush = false
        if (outcome.shouldSendNotification) {
            sentPush = notifier.sendNeutralOrientationPrompt(settings.discreetModeEnabled)
            if (sentPush) {
                prefs.recordNotificationSent()
            }
        }
        val finalDecision = outcome.decision.copy(wasNotified = sentPush)
        val id = dao.insertJitaiDecision(finalDecision.toEntity())
        return finalDecision.copy(id = id)
    }

    /**
     * «Preparar plan B» pulsado en «Mi día». La alternativa se enseña en la app; no se manda
     * aviso (la persona ya la está viendo) ni se gasta uno de los del día.
     */
    suspend fun activateVulnerableWindowPrompt(item: DayPlanItem): JitaiDecisionRecord {
        windowMutex.withLock {
            val deferrals = prefs.deferredWindows()
            val pending = deferrals.filter { it.belongsTo(item) }
            // Si esperaba un recordatorio aplazado, ya no hace falta: lo está viendo.
            if (pending.any { WindowDeferral.isTimely(it, System.currentTimeMillis()) }) {
                prefs.claimWindowPrompt(item.id, item.timeLabel)
            }
            if (pending.isNotEmpty()) prefs.setDeferredWindows(deferrals - pending.toSet())
        }
        val decision = offerVulnerableWindowAlternative(item, requestedInApp = true)
        syncSchedule()
        return decision
    }

    private suspend fun offerVulnerableWindowAlternative(
        item: DayPlanItem,
        requestedInApp: Boolean
    ): JitaiDecisionRecord {
        val settings = settingsFlow.first()
        val outcome = JitaiEngine.evaluateVulnerableWindowStart(
            planItem = item,
            settings = settings,
            requestedInApp = requestedInApp
        )
        var sentPush = false
        if (outcome.shouldSendNotification) {
            sentPush = notifier.sendNeutralOrientationPrompt(
                discreetMode = settings.discreetModeEnabled,
                customNeutralSubtitle = "Tienes preparada una alternativa tranquila para esta hora.",
                withNotNowAction = true
            )
            if (sentPush) {
                prefs.recordNotificationSent()
            }
        }
        val finalDecision = outcome.decision.copy(wasNotified = sentPush)
        val id = dao.insertJitaiDecision(finalDecision.toEntity())
        return finalDecision.copy(id = id)
    }

    /**
     * Llega la hora de un disparo programado (lo llama el receptor de alarmas, con la app
     * abierta o cerrada). Vuelve a mirar el estado: si la persona ya respondió, completó el
     * ancla o la borró, no se hace nada.
     */
    suspend fun handleScheduledTrigger(
        kind: TriggerKind,
        planItemId: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        rolloverDayIfNeeded()
        when (kind) {
            TriggerKind.REEVALUATION -> announceReevaluationDue(nowMillis)
            TriggerKind.VULNERABLE_WINDOW -> if (planItemId != null) {
                windowMutex.withLock { handleWindowStart(planItemId, nowMillis) }
            }
        }
        syncSchedule()
    }

    private suspend fun handleWindowStart(planItemId: Long, nowMillis: Long) {
        val item = dao.getDayPlanItem(planItemId)?.toDomain()
        val settings = settingsFlow.first()
        val deferrals = prefs.deferredWindows()
        val own = deferrals.filter { it.planItemId == planItemId }
        val action = WindowDeferral.decide(
            item = item,
            settings = settings,
            deferral = item?.let { current -> own.firstOrNull { it.belongsTo(current) } },
            // Una misma franja avisa como mucho una vez al día, aunque su alarma vuelva a
            // sonar (por ejemplo, si se atrasa el reloj).
            alreadyPromptedToday = item != null && prefs.wasWindowPromptedToday(item.id, item.timeLabel),
            nowMillis = nowMillis
        )
        if (item == null || action == WindowStartAction.Skip) {
            if (own.isNotEmpty()) prefs.setDeferredWindows(deferrals - own.toSet())
            return
        }
        when (action) {
            is WindowStartAction.Defer -> {
                prefs.setDeferredWindows(deferrals - own.toSet() + action.deferral)
                dao.insertJitaiDecision(
                    JitaiEngine.deferredWindowRecord(item, settings, nowMillis).toEntity()
                )
            }

            WindowStartAction.Offer -> {
                if (own.isNotEmpty()) prefs.setDeferredWindows(deferrals - own.toSet())
                if (prefs.claimWindowPrompt(item.id, item.timeLabel)) {
                    offerVulnerableWindowAlternative(item, requestedInApp = false)
                }
            }

            WindowStartAction.Wait, WindowStartAction.Skip -> Unit
        }
    }

    private suspend fun announceReevaluationDue(nowMillis: Long) {
        val settings = settingsFlow.first()
        // Ya respondida o descartada: no se pregunta dos veces.
        if (settings.reevalDueAtMillis == 0L) return
        // Y cada reevaluación se anuncia una sola vez, suene la alarma las veces que suene.
        if (!prefs.claimReevaluationAnnouncement(settings.reevalDueAtMillis)) return

        val outcome = JitaiEngine.evaluateReevaluationDue(settings, nowMillis)
        var sentPush = false
        if (outcome.shouldSendNotification) {
            sentPush = notifier.sendNeutralOrientationPrompt(
                discreetMode = settings.discreetModeEnabled,
                customNeutralSubtitle = "Han pasado unos minutos. ¿Cómo sigue todo?",
                reevaluation = true,
                withNotNowAction = true
            )
            if (sentPush) {
                prefs.recordNotificationSent()
            }
        }
        dao.insertJitaiDecision(outcome.decision.copy(wasNotified = sentPush).toEntity())
    }

    /** «Ahora no» pulsado en el propio aviso: misma pausa de 4 h que dentro de la app. */
    suspend fun snoozeFromNotification() {
        val pending = dao.latestNotifiedPendingDecision()
        if (pending?.actionKind == JitaiActionKind.INVITE_CRAVING_REEVALUATION.name) {
            prefs.clearTwentyMinuteReevaluation()
        }
        rejectJitaiSuggestionWithFourHourPause(pending?.id ?: 0L)
        notifier.cancelCurrentPrompt()
        syncSchedule()
    }

    /** Al arrancar la app o el teléfono, o si cambia el reloj: plan del día y alarmas al día. */
    suspend fun refreshDayAndSchedule() {
        rolloverDayIfNeeded()
        syncSchedule()
    }

    /** «Mi día» es diario: con la fecha nueva, lo marcado ayer vuelve a estar por hacer. */
    private suspend fun rolloverDayIfNeeded() {
        if (prefs.markPlanDay()) {
            dao.resetDayPlanCompletion()
        }
    }

    suspend fun syncSchedule(nowMillis: Long = System.currentTimeMillis()) {
        scheduleMutex.withLock {
            val plan = dayPlanFlow.first()
            val planIds = plan.map { it.id }.toSet()
            val triggers = JitaiSchedulePlanner.planTriggers(
                nowMillis = nowMillis,
                settings = settingsFlow.first(),
                dayPlan = plan,
                deferredWindows = prefs.deferredWindows()
            )
            // Las anclas con alarma puesta se guardan también en disco: si se borra una y el
            // proceso muere antes de llegar aquí, el siguiente sabe que tiene que cancelarla.
            val previouslyScheduled = prefs.scheduledPlanItemIds()
            val nowScheduled = triggers.mapNotNull { it.planItemId }.toSet()
            // Lo nuevo se anota antes de poner la alarma y lo viejo se quita después de
            // cancelarla: en ningún momento hay una alarma puesta que no conste en disco.
            if (!previouslyScheduled.containsAll(nowScheduled)) {
                prefs.setScheduledPlanItemIds(previouslyScheduled + nowScheduled)
            }
            scheduler.sync(
                triggers = triggers,
                knownPlanItemIds = planIds + lastKnownPlanItemIds + previouslyScheduled
            )
            if (nowScheduled != previouslyScheduled) {
                prefs.setScheduledPlanItemIds(nowScheduled)
            }
            lastKnownPlanItemIds = planIds
        }
    }

    suspend fun rejectJitaiSuggestionWithFourHourPause(decisionId: Long) {
        if (decisionId > 0L) {
            dao.updateDecisionResponse(decisionId, JitaiDecisionRecord.RESPONSE_SNOOZED_4H)
        }
        prefs.activateFourHourRejectionPause()
    }

    suspend fun acknowledgeJitaiSuggestion(decisionId: Long) {
        if (decisionId > 0L) {
            dao.updateDecisionResponse(decisionId, JitaiDecisionRecord.RESPONSE_ACCEPTED)
        }
    }

    /** `null` retira la valoración. */
    suspend fun rateNotice(decisionId: Long, rating: NoticeRating?) {
        if (decisionId > 0L) dao.updateNoticeRating(decisionId, rating?.name)
    }

    suspend fun clearFourHourPause() {
        prefs.clearRejectionPause()
    }

    suspend fun dismissTwentyMinuteReevaluation() {
        prefs.clearTwentyMinuteReevaluation()
        dao.resolvePendingDecisionsOfKind(
            JitaiActionKind.INVITE_CRAVING_REEVALUATION.name,
            JitaiDecisionRecord.RESPONSE_DISMISSED
        )
        notifier.cancelCurrentPrompt()
    }

    suspend fun saveZone(zone: PersonalZone) {
        dao.upsertZone(zone.toEntity())
    }

    suspend fun deleteZone(zoneId: Long) {
        val settings = settingsFlow.first()
        if (settings.activeZoneId == zoneId) {
            prefs.setActiveZoneId(null)
        }
        dao.deleteZone(zoneId)
    }

    fun hasLocationPermission(): Boolean = zoneMonitor.hasLocationPermission()

    fun hasNotificationPermission(): Boolean = notifier.hasNotificationPermission()

    suspend fun scanCurrentLocationLocally(): Pair<LocalGpsSnapshot?, PersonalZone?> {
        val snapshot = zoneMonitor.captureCurrentLocationOnDevice() ?: return null to null
        val zones = zonesFlow.first()
        val match = zoneMonitor.findMatchingZone(snapshot, zones)?.first
        if (match != null) {
            registerZoneContext(match)
        }
        return snapshot to match
    }

    suspend fun saveDayPlanItem(item: DayPlanItem) {
        dao.upsertDayPlanItem(item.toEntity())
    }

    suspend fun toggleDayPlanCompleted(item: DayPlanItem) {
        dao.updateDayPlanItem(item.copy(completed = !item.completed).toEntity())
    }

    suspend fun deleteDayPlanItem(itemId: Long) {
        dao.deleteDayPlanItem(itemId)
    }

    suspend fun recordCopingPractice(
        toolId: String,
        toolTitle: String,
        durationSeconds: Int,
        // Solo se anota una valoración si la persona la ha dado; terminar una respiración
        // no significa que haya servido.
        helpfulRating: Int? = null
    ) {
        dao.insertCopingSession(
            CopingSessionLogEntity(
                timestampMillis = System.currentTimeMillis(),
                toolId = toolId,
                toolTitle = toolTitle,
                durationSeconds = durationSeconds,
                helpfulRating = helpfulRating
            )
        )
    }

    suspend fun saveMilestoneReflection(reflection: MilestoneReflection) {
        val existing = milestonesFlow.first().firstOrNull { it.checkpointWeek == reflection.checkpointWeek }
        dao.upsertMilestoneReflection(
            MilestoneReflectionEntity(
                id = existing?.id ?: 0L,
                checkpointWeek = reflection.checkpointWeek,
                // Corregir un hito no lo cambia de fecha: sus 30 días son los de entonces.
                timestampMillis = existing?.timestampMillis ?: System.currentTimeMillis(),
                daysUsedLastMonth = reflection.daysUsedLastMonth,
                lossOfControlEpisodes = reflection.lossOfControlEpisodes,
                wellbeingScore = reflection.wellbeingScore,
                goalAttainmentScore = reflection.goalAttainmentScore,
                reflectionNote = reflection.reflectionNote.trim()
            )
        )
    }

    suspend fun updateThresholds(
        cravingThreshold: Int,
        controlThreshold: Int,
        maxDailyNotifications: Int,
        quietStartHour: Int,
        quietEndHour: Int
    ) {
        prefs.updateExperimentalThresholds(
            cravingThreshold = cravingThreshold,
            controlThreshold = controlThreshold,
            maxDailyNotifications = maxDailyNotifications,
            quietStartHour = quietStartHour,
            quietEndHour = quietEndHour
        )
    }

    suspend fun setOptionalGpsEnabled(enabled: Boolean) = prefs.setOptionalGpsEnabled(enabled)
    suspend fun setNotificationsEnabled(enabled: Boolean) = prefs.setNotificationsEnabled(enabled)
    suspend fun setDiscreetModeEnabled(enabled: Boolean) = prefs.setDiscreetModeEnabled(enabled)
    suspend fun setScreenShieldEnabled(enabled: Boolean) = prefs.setScreenShieldEnabled(enabled)
    suspend fun setAppLockEnabled(enabled: Boolean) = prefs.setAppLockEnabled(enabled)
    suspend fun setLossOfControlDefinition(text: String) = prefs.setLossOfControlDefinition(text)
    suspend fun setHapticsEnabled(enabled: Boolean) = prefs.setHapticsEnabled(enabled)
    suspend fun setLargeTextEnabled(enabled: Boolean) = prefs.setLargeTextEnabled(enabled)
    suspend fun setThemePreference(theme: ThemePreference) = prefs.setThemePreference(theme)

    suspend fun updatePersonalOrientation(motto: String, goal: ProgramGoalType, week: Int) {
        prefs.updatePersonalOrientation(motto, goal, week)
    }

    suspend fun updateNurseProfile(profile: NurseNavigatorProfile) {
        prefs.updateNurseProfile(profile)
    }

    /**
     * Aviso de prueba de Ajustes. Lo pide la persona para ver cómo se verá, así que sale
     * siempre: no pasa por el motor, no respeta silencio ni pausa y no cuenta para el tope.
     */
    fun sendTestNeutralNotification(discreetMode: Boolean): Boolean {
        return notifier.sendNeutralOrientationPrompt(discreetMode)
    }

    fun computePrivateMilestones(
        checkIns: List<EmaCheckIn>,
        zones: List<PersonalZone>,
        planItems: List<DayPlanItem>,
        copingSessions: List<CopingSessionLog>,
        settings: JitaiExperimentalSettings
    ): List<PrivateMilestoneBadge> {
        val vulnerableWithAlt = planItems.count { it.isVulnerableWindow && it.chosenAlternative.isNotBlank() }
        return listOf(
            PrivateMilestoneBadge(
                id = "first_compass",
                title = "Mapa propio",
                description = "Tener ubicados tus espacios refugio y lugares sensibles.",
                unlocked = zones.size >= 2,
                progressLabel = if (zones.size >= 2) "Activo" else "En camino"
            ),
            PrivateMilestoneBadge(
                id = "flexible_alternatives",
                title = "Un Plan B amable",
                description = "Dejar pensada una alternativa tranquila para tus horas difíciles.",
                unlocked = vulnerableWithAlt >= 1,
                progressLabel = if (vulnerableWithAlt >= 1) "Listo" else "Opcional"
            ),
            PrivateMilestoneBadge(
                id = "calm_practice",
                title = "Pausa respirada",
                description = "Dedicar unos minutos a bajar revoluciones en el cuerpo.",
                unlocked = copingSessions.isNotEmpty(),
                progressLabel = if (copingSessions.isNotEmpty()) "Integrado" else "Abierto"
            ),
            PrivateMilestoneBadge(
                id = "self_observation",
                title = "Escucha sin juicio",
                description = "Parar a notar cómo estás sin exigirte perfección.",
                unlocked = checkIns.size >= 3,
                progressLabel = if (checkIns.size >= 3) "Presente" else "Suave"
            )
        )
    }

    fun calculateLast7DaysAdherencePercent(checkIns: List<EmaCheckIn>): Int {
        val zoneId = ZoneId.systemDefault()
        return Adherence.last7DaysPercent(checkIns, LocalDate.now(zoneId), zoneId)
    }

    fun calculateAdherenceSinceStart(checkIns: List<EmaCheckIn>): Adherence.SinceStart? {
        val zoneId = ZoneId.systemDefault()
        return Adherence.sinceStart(checkIns, LocalDate.now(zoneId), zoneId)
    }

    suspend fun markWelcomeSeen() = prefs.setWelcomeSeen(true)

    suspend fun recordSummaryShared(cutMillis: Long) =
        prefs.recordSummaryShared(cutMillis, ZoneId.systemDefault())

    suspend fun wipeAllLocalData() = wipe { prefs.resetAllPreferences() }

    /**
     * Deja la app como recién instalada, con la demostración fechada hoy: los datos inventados
     * envejecen y a las semanas ya no enseñan nada. Borra también lo que hubiera de verdad,
     * así que la pantalla lo pregunta antes.
     */
    suspend fun restartShowcase() {
        wipe { prefs.resetProgramPreferences() }
        if (seedInitialDataIfEmpty(dao)) prefs.setShowcaseDataActive(true)
        syncSchedule()
    }

    private suspend fun wipe(resetPreferences: suspend () -> Unit) {
        dao.clearCheckIns()
        dao.clearZones()
        dao.clearDayPlan()
        dao.clearCopingSessions()
        dao.clearMilestones()
        dao.clearDecisions()
        deleteSummaryFile()
        // Primero se cancelan las alarmas de las anclas, mientras aún consta cuáles hay.
        syncSchedule()
        resetPreferences()
        // El plan que se cree a partir de ahora es de hoy: sin esto, una app que viene de
        // una actualización lo trataría como heredado y lo reiniciaría.
        prefs.markPlanDay()
        notifier.cancelCurrentPrompt()
        // Y con las preferencias ya vacías se cancela también la reevaluación pendiente.
        syncSchedule()
    }
}

/** Entradas del planificador de avisos; ver [BrujulaRepository.scheduleInputsFlow]. */
data class ScheduleInputs(
    val notificationsEnabled: Boolean,
    val reevalDueAtMillis: Long,
    /** (id, hora, completada) de cada franja sensible. */
    val vulnerableWindows: List<Triple<Long, String, Boolean>>
)
