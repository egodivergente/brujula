package es.brujula.jitai.core.jitai

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import es.brujula.jitai.MainActivity
import es.brujula.jitai.R
import es.brujula.jitai.core.jitai.schedule.JitaiAlarmReceiver

/**
 * Emisor de notificaciones locales neutras y discretas (DAFO A1 → CAME AF1).
 * Nunca incluye términos de sustancias, sexualidad ni coordenadas en pantalla de bloqueo.
 */
class BrujulaNotifier(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "brujula_orientation_channel"
        private const val NOTIFICATION_ID = 4102
        private const val REEVALUATION_NOTIFICATION_ID = 4103
        private const val REQUEST_OPEN = 0
        private const val REQUEST_OPEN_REEVALUATION = 1
        private const val REQUEST_NOT_NOW = 2
        const val EXTRA_OPEN_DESTINATION = "open_destination"
        const val EXTRA_REEVALUATION = "reevaluation"
    }

    init {
        ensureChannel()
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Orientación personal discreta",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos neutros acordados (máximo 2 al día, respetando horas de silencio)."
            setShowBadge(false)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    /**
     * [reevaluation] abre el check-in como «¿cómo sigue todo?». [withNotNowAction] añade al
     * aviso el botón «Ahora no», que pausa los avisos 4 horas sin tener que abrir la app.
     */
    fun sendNeutralOrientationPrompt(
        discreetMode: Boolean,
        customNeutralSubtitle: String? = null,
        reevaluation: Boolean = false,
        withNotNowAction: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission()) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DESTINATION, "checkin")
            putExtra(EXTRA_REEVALUATION, reevaluation)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            if (reevaluation) REQUEST_OPEN_REEVALUATION else REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (discreetMode) {
            "BRÚJULA · Nota personal"
        } else {
            "BRÚJULA · Momento de orientación"
        }
        val body = if (discreetMode) {
            "Tienes una pausa breve disponible cuando te venga bien."
        } else {
            customNeutralSubtitle ?: "¿Te apetece comprobar cómo te encuentras en 20 segundos?"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_compass)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .apply {
                if (withNotNowAction) {
                    val notNow = PendingIntent.getBroadcast(
                        context,
                        REQUEST_NOT_NOW,
                        Intent(context, JitaiAlarmReceiver::class.java)
                            .setAction(JitaiAlarmReceiver.ACTION_NOT_NOW),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    addAction(0, "Ahora no", notNow)
                }
            }
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return try {
            NotificationManagerCompat.from(context).notify(
                // Un recordatorio posterior no debe tapar la reevaluación sin responder.
                if (reevaluation) REEVALUATION_NOTIFICATION_ID else NOTIFICATION_ID,
                notification
            )
            true
        } catch (_: SecurityException) {
            // El permiso puede retirarse justo entre la comprobación y el envío.
            false
        }
    }

    fun cancelCurrentPrompt() {
        NotificationManagerCompat.from(context).apply {
            cancel(NOTIFICATION_ID)
            cancel(REEVALUATION_NOTIFICATION_ID)
        }
    }
}
