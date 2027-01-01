package es.brujula.jitai.core.privacy

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Si la app está abierta con llave o sin ella. Vive en el `ViewModel`: girar la pantalla no
 * vuelve a pedir la huella, y arrancar de cero sí.
 *
 * Los instantes son los de `SystemClock.elapsedRealtime()`, que no cambia si se toca la hora.
 */
class AppLockSession {

    var unlocked by mutableStateOf(false)
        private set

    private var leftAtMillis: Long? = null

    fun markUnlocked() {
        unlocked = true
        leftAtMillis = null
    }

    fun onLeave(nowMillis: Long) {
        if (leftAtMillis == null) leftAtMillis = nowMillis
    }

    /** Una salida corta (una llamada, copiar un dato) no obliga a identificarse otra vez. */
    fun onReturn(nowMillis: Long) {
        val leftAt = leftAtMillis ?: return
        leftAtMillis = null
        if (nowMillis - leftAt >= GRACE_MILLIS) unlocked = false
    }

    /**
     * Sin bloqueo en el teléfono no hay con qué identificarse: antes de dejar a alguien fuera
     * de su propia app, se deja entrar.
     */
    fun needsUnlock(lockEnabled: Boolean, deviceSecure: () -> Boolean): Boolean =
        lockEnabled && !unlocked && deviceSecure()

    companion object {
        const val GRACE_MILLIS = 30_000L
    }
}
