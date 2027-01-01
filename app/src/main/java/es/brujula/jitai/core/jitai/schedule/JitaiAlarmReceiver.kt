package es.brujula.jitai.core.jitai.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import es.brujula.jitai.BrujulaApp
import kotlinx.coroutines.launch

/**
 * Punto de decisión fuera de la app: llega la hora de una reevaluación o de una franja
 * sensible, o la persona responde «Ahora no» desde el propio aviso. No decide nada: delega
 * en el repositorio, que aplica las reglas del motor con el estado de ese instante.
 */
class JitaiAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? BrujulaApp ?: return
        val action = intent.action ?: return
        val kind = intent.getStringExtra(EXTRA_KIND)
            ?.let { runCatching { TriggerKind.valueOf(it) }.getOrNull() }
        val planItemId = intent.getLongExtra(EXTRA_PLAN_ITEM_ID, -1L).takeIf { it > 0L }

        val pending = goAsync()
        app.applicationScope.launch {
            try {
                when (action) {
                    ACTION_TRIGGER -> if (kind != null) {
                        app.repository.handleScheduledTrigger(kind, planItemId)
                    }

                    ACTION_NOT_NOW -> app.repository.snoozeFromNotification()
                }
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo atender $action", error)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BrujulaJitai"
        const val ACTION_TRIGGER = "es.brujula.jitai.action.TRIGGER"
        const val ACTION_NOT_NOW = "es.brujula.jitai.action.NOT_NOW"
        const val EXTRA_KIND = "kind"
        const val EXTRA_PLAN_ITEM_ID = "plan_item_id"
    }
}
