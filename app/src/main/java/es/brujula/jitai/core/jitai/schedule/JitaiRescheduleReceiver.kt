package es.brujula.jitai.core.jitai.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import es.brujula.jitai.BrujulaApp
import kotlinx.coroutines.launch

/**
 * Las alarmas se pierden al reiniciar el teléfono o actualizar la app, y dejan de coincidir
 * con la hora local si cambia el reloj o la zona horaria. En esos casos se vuelven a calcular.
 */
class JitaiRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val app = context.applicationContext as? BrujulaApp ?: return
        val pending = goAsync()
        app.applicationScope.launch {
            try {
                app.repository.refreshDayAndSchedule()
            } catch (error: Exception) {
                Log.w("BrujulaJitai", "No se pudieron reprogramar los avisos", error)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
