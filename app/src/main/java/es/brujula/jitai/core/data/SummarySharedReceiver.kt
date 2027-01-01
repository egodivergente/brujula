package es.brujula.jitai.core.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import es.brujula.jitai.BrujulaApp
import kotlinx.coroutines.launch

/**
 * El corte del próximo resumen se guarda cuando la persona elige a dónde mandar este. Si
 * cierra el menú de compartir sin elegir, Android no avisa y el periodo sigue abierto.
 *
 * El menú de Huawei no avisa tampoco de lo elegido (comprobado en un P30 Pro con Android 10):
 * allí cuenta como compartido cuando otra app pasa delante con el menú abierto.
 */
class SummarySharedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? BrujulaApp ?: return
        val cutMillis = intent.getLongExtra(EXTRA_CUT, 0L).takeIf { it > 0L } ?: return
        val pending = goAsync()
        app.applicationScope.launch {
            try {
                app.repository.recordSummaryShared(cutMillis)
            } catch (error: Exception) {
                Log.w("BrujulaResumen", "No se pudo guardar el corte del resumen", error)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val EXTRA_CUT = "cut_millis"

        /** La pantalla ha dejado de verse con el menú de compartir abierto. */
        fun leftWithMenuOpen(context: Context, cutMillis: Long) {
            if (!Build.MANUFACTURER.equals("HUAWEI", ignoreCase = true)) return
            // Si lo que pasó es que se apagó la pantalla, no se ha mandado nada.
            if (context.getSystemService(PowerManager::class.java)?.isInteractive != true) return
            context.sendBroadcast(
                Intent(context, SummarySharedReceiver::class.java).putExtra(EXTRA_CUT, cutMillis)
            )
        }

        /** El menú de compartir del sistema, que avisa aquí de lo elegido. */
        fun chooser(context: Context, share: Intent, cutMillis: Long): Intent {
            // El sistema añade qué app se eligió, así que no puede ser inmutable.
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val chosen = PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, SummarySharedReceiver::class.java).putExtra(EXTRA_CUT, cutMillis),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable
            )
            return Intent.createChooser(share, "Compartir resumen", chosen.intentSender)
        }
    }
}
