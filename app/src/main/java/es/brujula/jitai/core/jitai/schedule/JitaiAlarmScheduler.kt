package es.brujula.jitai.core.jitai.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * Alarmas locales con [AlarmManager.setAndAllowWhileIdle]: llegan aunque el teléfono esté en
 * reposo y no necesitan el permiso de alarmas exactas. A cambio el sistema puede retrasarlas
 * unos minutos, que para un aviso de acompañamiento es un margen aceptable.
 */
class JitaiAlarmScheduler(private val context: Context) : TriggerScheduler {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    override fun sync(triggers: List<ScheduledTrigger>, knownPlanItemIds: Collection<Long>) {
        val manager = alarmManager ?: return
        val wanted = triggers.associateBy { it.requestCode }
        val known = knownPlanItemIds.map { JitaiSchedulePlanner.requestCodeForPlanItem(it) } +
            JitaiSchedulePlanner.REEVALUATION_REQUEST_CODE

        (known + wanted.keys).distinct().forEach { requestCode ->
            val trigger = wanted[requestCode]
            if (trigger == null) {
                existingPendingIntent(requestCode)?.let { pending ->
                    manager.cancel(pending)
                    pending.cancel()
                }
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    trigger.atMillis,
                    pendingIntentFor(trigger)
                )
            }
        }
    }

    private fun baseIntent(): Intent =
        Intent(context, JitaiAlarmReceiver::class.java).setAction(JitaiAlarmReceiver.ACTION_TRIGGER)

    private fun pendingIntentFor(trigger: ScheduledTrigger): PendingIntent {
        val intent = baseIntent()
            .putExtra(JitaiAlarmReceiver.EXTRA_KIND, trigger.kind.name)
            .putExtra(JitaiAlarmReceiver.EXTRA_PLAN_ITEM_ID, trigger.planItemId ?: -1L)
        return PendingIntent.getBroadcast(
            context,
            trigger.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun existingPendingIntent(requestCode: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            baseIntent(),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
}
