package es.brujula.jitai

import android.app.Application
import es.brujula.jitai.core.data.BrujulaRepository
import es.brujula.jitai.core.data.SummaryFile
import es.brujula.jitai.core.database.BrujulaDatabase
import es.brujula.jitai.core.datastore.PreferencesRepository
import es.brujula.jitai.core.jitai.BrujulaNotifier
import es.brujula.jitai.core.jitai.schedule.JitaiAlarmScheduler
import es.brujula.jitai.core.location.LocalZoneMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BrujulaApp : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val repository: BrujulaRepository by lazy {
        val preferences = PreferencesRepository(this)
        val database = BrujulaDatabase.getInstance(this, applicationScope) {
            // Instalación nueva: lo que hay dentro son datos inventados y la app lo dirá.
            preferences.setShowcaseDataActive(true)
        }
        val notifier = BrujulaNotifier(this)
        val zoneMonitor = LocalZoneMonitor(this)
        BrujulaRepository(
            dao = database.brujulaDao(),
            prefs = preferences,
            notifier = notifier,
            zoneMonitor = zoneMonitor,
            scheduler = JitaiAlarmScheduler(this),
            deleteSummaryFile = { SummaryFile.delete(this) }
        )
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            // Al arrancar: plan del día al día y alarmas al día. Después, las alarmas siguen
            // al estado: cada cambio en el plan o en los ajustes las vuelve a calcular.
            runCatching { repository.refreshDayAndSchedule() }
            repository.scheduleInputsFlow.collect {
                runCatching { repository.syncSchedule() }
            }
        }
    }
}
