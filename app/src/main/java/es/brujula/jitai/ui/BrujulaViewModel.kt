package es.brujula.jitai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import es.brujula.jitai.core.data.Adherence
import es.brujula.jitai.core.data.BrujulaRepository
import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.jitai.NoticeUtility
import es.brujula.jitai.core.jitai.NoticeUtilitySummary
import es.brujula.jitai.core.jitai.ProximalOutcomeSummary
import es.brujula.jitai.core.jitai.ProximalOutcomes
import es.brujula.jitai.core.jitai.schedule.PlanTime
import es.brujula.jitai.core.location.LocalGpsSnapshot
import es.brujula.jitai.core.model.CompassBearingState
import es.brujula.jitai.core.model.CompassReading
import es.brujula.jitai.core.model.CopingSessionLog
import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.DayTimeBlock
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.MilestoneCounts
import es.brujula.jitai.core.model.MilestoneReflection
import es.brujula.jitai.core.model.NoticeRating
import es.brujula.jitai.core.model.NurseNavigatorProfile
import es.brujula.jitai.core.model.PersonalZone
import es.brujula.jitai.core.model.PrivateMilestoneBadge
import es.brujula.jitai.core.model.ProgramGoalType
import es.brujula.jitai.core.model.ThemePreference
import es.brujula.jitai.core.model.ZoneCategory
import es.brujula.jitai.core.privacy.AppLockSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BrujulaUiState(
    val settings: JitaiExperimentalSettings = JitaiExperimentalSettings(),
    val nurseProfile: NurseNavigatorProfile = NurseNavigatorProfile(),
    val checkIns: List<EmaCheckIn> = emptyList(),
    val zones: List<PersonalZone> = emptyList(),
    val dayPlan: List<DayPlanItem> = emptyList(),
    val copingSessions: List<CopingSessionLog> = emptyList(),
    val milestones: List<MilestoneReflection> = emptyList(),
    val jitaiDecisions: List<JitaiDecisionRecord> = emptyList(),
    val compassBearing: CompassBearingState = CompassBearingState.SERENE_HORIZON,
    val compassReading: CompassReading = CompassReading.NEUTRAL,
    val activeZone: PersonalZone? = null,
    val privateBadges: List<PrivateMilestoneBadge> = emptyList(),
    val adherenceLast7DaysPercent: Int = 0,
    val adherenceSinceStart: Adherence.SinceStart? = null,
    /** Todas las decisiones que llegaron a sonar, aunque ya no quepan en el diario. */
    val notifiedDecisions: List<JitaiDecisionRecord> = emptyList(),
    val noticeUtility: NoticeUtilitySummary = NoticeUtilitySummary.EMPTY,
    val proximalOutcome: ProximalOutcomeSummary = ProximalOutcomeSummary.EMPTY,
    val lastGpsSnapshot: LocalGpsSnapshot? = null,
    val gpsStatusMessage: String? = null,
    val statusBannerMessage: String? = null,
    val isReevaluationMode: Boolean = false,
    /** `false` solo en el primer instante, antes de leer lo guardado en el teléfono. */
    val isLoaded: Boolean = false
)

private data class CoreStreamsBundle(
    val settings: JitaiExperimentalSettings,
    val nurse: NurseNavigatorProfile,
    val checkIns: List<EmaCheckIn>,
    val zones: List<PersonalZone>,
    val dayPlan: List<DayPlanItem>
)

private data class SecondaryStreamsBundle(
    val copingSessions: List<CopingSessionLog>,
    val milestones: List<MilestoneReflection>,
    val decisions: List<JitaiDecisionRecord>,
    val notified: List<JitaiDecisionRecord>
)

/** Lo que se contesta en un hito, ya completo. */
data class MilestoneAnswers(
    val checkpointWeek: Int,
    val daysUsed: Int,
    val lossOfControlEpisodes: Int,
    val lossOfControlDefinition: String,
    val wellbeing: Int,
    val goalAttainment: Int,
    val note: String
)

private data class EphemeralUiFeedback(
    val gpsSnapshot: LocalGpsSnapshot? = null,
    val gpsMessage: String? = null,
    val bannerMessage: String? = null,
    val reevalMode: Boolean = false
)

class BrujulaViewModel(
    private val repository: BrujulaRepository
) : ViewModel() {

    val appLock = AppLockSession()

    private val ephemeralState = MutableStateFlow(EphemeralUiFeedback())

    private val coreBundleFlow = combine(
        repository.settingsFlow,
        repository.nurseProfileFlow,
        repository.checkInsFlow,
        repository.zonesFlow,
        repository.dayPlanFlow
    ) { settings, nurse, checkIns, zones, dayPlan ->
        CoreStreamsBundle(settings, nurse, checkIns, zones, dayPlan)
    }

    private val secondaryBundleFlow = combine(
        repository.copingSessionsFlow,
        repository.milestonesFlow,
        repository.jitaiDecisionsFlow,
        repository.notifiedDecisionsFlow
    ) { coping, milestones, decisions, notified ->
        SecondaryStreamsBundle(coping, milestones, decisions, notified)
    }

    val uiState: StateFlow<BrujulaUiState> = combine(
        coreBundleFlow,
        secondaryBundleFlow,
        ephemeralState
    ) { core, secondary, ephemeral ->
        val activeZone = core.zones.firstOrNull { it.id == core.settings.activeZoneId }
        val bearing = JitaiEngine.deriveCompassBearingState(
            latestCheckIn = core.checkIns.firstOrNull(),
            activeZone = activeZone,
            settings = core.settings
        )
        val badges = repository.computePrivateMilestones(
            checkIns = core.checkIns,
            zones = core.zones,
            planItems = core.dayPlan,
            copingSessions = secondary.copingSessions,
            settings = core.settings
        )
        val adherence = repository.calculateLast7DaysAdherencePercent(core.checkIns)

        BrujulaUiState(
            settings = core.settings,
            nurseProfile = core.nurse,
            checkIns = core.checkIns,
            zones = core.zones,
            dayPlan = core.dayPlan,
            copingSessions = secondary.copingSessions,
            milestones = secondary.milestones,
            jitaiDecisions = secondary.decisions,
            compassBearing = bearing,
            compassReading = CompassReading.of(core.checkIns.firstOrNull()),
            activeZone = activeZone,
            privateBadges = badges,
            adherenceLast7DaysPercent = adherence,
            adherenceSinceStart = repository.calculateAdherenceSinceStart(core.checkIns),
            notifiedDecisions = secondary.notified,
            noticeUtility = NoticeUtility.summarize(secondary.notified),
            proximalOutcome = ProximalOutcomes.summarize(core.checkIns, secondary.copingSessions),
            lastGpsSnapshot = ephemeral.gpsSnapshot,
            gpsStatusMessage = ephemeral.gpsMessage,
            statusBannerMessage = ephemeral.bannerMessage,
            isReevaluationMode = ephemeral.reevalMode,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = BrujulaUiState()
    )

    fun enterReevaluationMode(enabled: Boolean) {
        ephemeralState.value = ephemeralState.value.copy(reevalMode = enabled)
    }

    fun clearBannerMessage() {
        ephemeralState.value = ephemeralState.value.copy(bannerMessage = null)
    }

    fun markWelcomeSeen() {
        viewModelScope.launch { repository.markWelcomeSeen() }
    }

    fun submitEmaCheckIn(
        mood: Int,
        craving: Int,
        sexualDesire: Int,
        perceivedControl: Int,
        availableForSupport: Boolean,
        isDriving: Boolean,
        personalNote: String,
        isReevaluation: Boolean,
        onEvaluated: (JitaiDecisionRecord) -> Unit = {}
    ) {
        viewModelScope.launch {
            val checkIn = EmaCheckIn(
                timestampMillis = System.currentTimeMillis(),
                mood = mood,
                craving = craving,
                sexualDesire = sexualDesire,
                perceivedControl = perceivedControl,
                availableForSupport = availableForSupport,
                isDriving = isDriving,
                personalNote = personalNote.trim(),
                isReevaluation = isReevaluation
            )
            val decision = repository.submitCheckIn(checkIn)
            ephemeralState.value = ephemeralState.value.copy(
                reevalMode = false,
                bannerMessage = null
            )
            onEvaluated(decision)
        }
    }

    fun rejectCurrentSuggestionWithPause(decisionId: Long) {
        viewModelScope.launch {
            repository.rejectJitaiSuggestionWithFourHourPause(decisionId)
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "Avisos en silencio durante 4 horas."
            )
        }
    }

    fun acceptCurrentSuggestion(decisionId: Long) {
        viewModelScope.launch {
            repository.acknowledgeJitaiSuggestion(decisionId)
        }
    }

    /** `null` retira la valoración. */
    fun rateNotice(decisionId: Long, rating: NoticeRating?) {
        viewModelScope.launch { repository.rateNotice(decisionId, rating) }
    }

    fun resumeAutomaticNotificationsNow() {
        viewModelScope.launch {
            repository.clearFourHourPause()
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "Avisos suaves reactivados."
            )
        }
    }

    fun dismissTwentyMinReeval() {
        viewModelScope.launch {
            repository.dismissTwentyMinuteReevaluation()
        }
    }

    fun savePersonalZone(
        id: Long = 0L,
        name: String,
        category: ZoneCategory,
        relativeX: Float,
        relativeY: Float,
        radiusMeters: Int,
        anchorReminder: String,
        attachCurrentGps: Boolean
    ) {
        viewModelScope.launch {
            val gps = if (attachCurrentGps && repository.hasLocationPermission()) {
                repository.scanCurrentLocationLocally().first
            } else {
                null
            }
            val zone = PersonalZone(
                id = id,
                name = name.trim().ifBlank { "Espacio personal" },
                category = category,
                relativeX = relativeX.coerceIn(-0.92f, 0.92f),
                relativeY = relativeY.coerceIn(-0.92f, 0.92f),
                latitude = gps?.latitude,
                longitude = gps?.longitude,
                radiusMeters = radiusMeters.coerceIn(100, 1000),
                anchorReminder = anchorReminder.trim(),
                enabled = true
            )
            repository.saveZone(zone)
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "«${zone.name}» guardado."
            )
        }
    }

    fun deletePersonalZone(zoneId: Long) {
        viewModelScope.launch {
            repository.deleteZone(zoneId)
        }
    }

    fun selectManualZoneContext(zone: PersonalZone?) {
        viewModelScope.launch {
            val decision = repository.registerZoneContext(zone)
            ephemeralState.value = ephemeralState.value.copy(
                gpsMessage = zone?.let { "En «${it.name}»" },
                bannerMessage = decision?.headline
            )
        }
    }

    fun checkLocalGpsAgainstZones() {
        viewModelScope.launch {
            if (!repository.hasLocationPermission()) {
                ephemeralState.value = ephemeralState.value.copy(
                    gpsMessage = "Sin permiso GPS · el mapa funciona en modo manual."
                )
                return@launch
            }
            val (snapshot, matchedZone) = repository.scanCurrentLocationLocally()
            if (snapshot == null) {
                ephemeralState.value = ephemeralState.value.copy(
                    gpsMessage = "Señal GPS no disponible ahora."
                )
            } else if (matchedZone != null) {
                ephemeralState.value = ephemeralState.value.copy(
                    gpsSnapshot = snapshot,
                    gpsMessage = "Cerca de «${matchedZone.name}».",
                    bannerMessage = matchedZone.name
                )
            } else {
                ephemeralState.value = ephemeralState.value.copy(
                    gpsSnapshot = snapshot,
                    gpsMessage = "En zona despejada."
                )
            }
        }
    }

    fun savePlanItem(
        id: Long = 0L,
        title: String,
        timeBlock: DayTimeBlock,
        timeLabel: String,
        isVulnerableWindow: Boolean,
        chosenAlternative: String
    ) {
        viewModelScope.launch {
            repository.saveDayPlanItem(
                DayPlanItem(
                    id = id,
                    title = title.trim().ifBlank { "Momento propio" },
                    timeBlock = timeBlock,
                    // Siempre «HH:mm»: es la hora a la que se programa el aviso de la franja.
                    timeLabel = PlanTime.normalize(timeLabel, fallback = timeBlock.hoursHint),
                    isVulnerableWindow = isVulnerableWindow,
                    chosenAlternative = chosenAlternative.trim(),
                    completed = false
                )
            )
        }
    }

    fun togglePlanItemDone(item: DayPlanItem) {
        viewModelScope.launch {
            repository.toggleDayPlanCompleted(item)
        }
    }

    fun deletePlanItem(itemId: Long) {
        viewModelScope.launch {
            repository.deleteDayPlanItem(itemId)
        }
    }

    fun triggerVulnerableSlotSupport(item: DayPlanItem) {
        viewModelScope.launch {
            val decision = repository.activateVulnerableWindowPrompt(item)
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = decision.explanation
            )
        }
    }

    fun logCompletedCopingSession(
        toolId: String,
        toolTitle: String,
        durationSeconds: Int,
        feltHelpful: Boolean
    ) {
        viewModelScope.launch {
            repository.recordCopingPractice(
                toolId = toolId,
                toolTitle = toolTitle,
                durationSeconds = durationSeconds,
                helpfulRating = if (feltHelpful) 5 else null
            )
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "Pausa guardada."
            )
        }
    }

    fun saveMilestone(answers: MilestoneAnswers) {
        if (!MilestoneCounts.areValid(answers.daysUsed, answers.lossOfControlEpisodes)) {
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "No se ha guardado: revisa los recuentos."
            )
            return
        }
        viewModelScope.launch {
            repository.setLossOfControlDefinition(answers.lossOfControlDefinition)
            repository.saveMilestoneReflection(
                MilestoneReflection(
                    checkpointWeek = answers.checkpointWeek,
                    timestampMillis = System.currentTimeMillis(),
                    daysUsedLastMonth = answers.daysUsed,
                    lossOfControlEpisodes = answers.lossOfControlEpisodes,
                    wellbeingScore = answers.wellbeing.coerceIn(0, 10),
                    goalAttainmentScore = answers.goalAttainment.coerceIn(0, 10),
                    reflectionNote = answers.note.trim()
                )
            )
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "Reflexión guardada."
            )
        }
    }

    fun saveOrientationSettings(motto: String, goal: ProgramGoalType, week: Int) {
        viewModelScope.launch {
            repository.updatePersonalOrientation(motto, goal, week)
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "Rumbo actualizado."
            )
        }
    }

    fun saveExperimentalRules(
        cravingThreshold: Int,
        controlThreshold: Int,
        maxDailyNotifications: Int,
        quietStartHour: Int,
        quietEndHour: Int
    ) {
        viewModelScope.launch {
            repository.updateThresholds(
                cravingThreshold = cravingThreshold,
                controlThreshold = controlThreshold,
                maxDailyNotifications = maxDailyNotifications,
                quietStartHour = quietStartHour,
                quietEndHour = quietEndHour
            )
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "Sensibilidad actualizada."
            )
        }
    }

    fun setOptionalGps(enabled: Boolean) {
        viewModelScope.launch { repository.setOptionalGpsEnabled(enabled) }
    }

    fun setNotifications(enabled: Boolean) {
        viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    }

    fun setDiscreetMode(enabled: Boolean) {
        viewModelScope.launch { repository.setDiscreetModeEnabled(enabled) }
    }

    fun setScreenShield(enabled: Boolean) {
        viewModelScope.launch { repository.setScreenShieldEnabled(enabled) }
    }

    fun setAppLock(enabled: Boolean) {
        // Quien lo activa ya está dentro: la primera petición llega la próxima vez que entre.
        if (enabled) appLock.markUnlocked()
        viewModelScope.launch { repository.setAppLockEnabled(enabled) }
    }

    fun setHaptics(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun setLargeText(enabled: Boolean) {
        viewModelScope.launch { repository.setLargeTextEnabled(enabled) }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { repository.setThemePreference(theme) }
    }

    fun saveNurseNavigatorProfile(profile: NurseNavigatorProfile) {
        viewModelScope.launch {
            repository.updateNurseProfile(profile)
            ephemeralState.value = ephemeralState.value.copy(
                bannerMessage = "Contacto guardado."
            )
        }
    }

    fun triggerTestNeutralNotification() {
        val sent = repository.sendTestNeutralNotification(uiState.value.settings.discreetModeEnabled)
        ephemeralState.value = ephemeralState.value.copy(
            bannerMessage = if (sent) "Aviso discreto enviado." else "Activa el permiso de notificaciones."
        )
    }

    /** Vacía el teléfono y vuelve a poner las tres semanas inventadas de fábrica. */
    fun restartShowcase() {
        viewModelScope.launch {
            repository.restartShowcase()
            ephemeralState.value = EphemeralUiFeedback(bannerMessage = "Demostración reiniciada.")
        }
    }

    fun deleteAllDataFromDevice() {
        viewModelScope.launch {
            repository.wipeAllLocalData()
            ephemeralState.value = EphemeralUiFeedback(
                bannerMessage = "Datos eliminados de este teléfono."
            )
        }
    }

    class Factory(private val repository: BrujulaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BrujulaViewModel(repository) as T
        }
    }
}
