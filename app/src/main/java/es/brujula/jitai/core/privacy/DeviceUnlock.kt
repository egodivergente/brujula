package es.brujula.jitai.core.privacy

import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi

/** ¿Tiene el teléfono PIN, patrón, contraseña o huella? */
fun isDeviceSecure(context: Context): Boolean =
    context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

/**
 * Pide la huella, la cara o el PIN con la pantalla del propio sistema. La app nunca ve ni
 * guarda el dato: solo recibe un sí o un no.
 */
class DeviceUnlock(
    private val activity: Activity,
    /** Android 9 y 10: el sistema responde a través de una pantalla aparte. */
    private val launchCredentialScreen: (Intent) -> Unit,
    private val onUnlocked: () -> Unit,
    private val onProblem: (String) -> Unit
) {

    fun ask(title: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            askWithPrompt(title)
        } else {
            askWithCredentialScreen(title)
        }
    }

    @SuppressLint("MissingPermission") // USE_BIOMETRIC está en el manifiesto y se concede al instalar.
    @RequiresApi(Build.VERSION_CODES.R)
    private fun askWithPrompt(title: String) {
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(
            CancellationSignal(),
            activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    // Cerrar la ventana no es un fallo: el botón sigue ahí.
                    val closedByPerson = errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    if (!closedByPerson) onProblem(errString?.toString().orEmpty())
                }
            }
        )
    }

    @Suppress("DEPRECATION")
    private fun askWithCredentialScreen(title: String) {
        val intent = activity.getSystemService(KeyguardManager::class.java)
            ?.createConfirmDeviceCredentialIntent(title, null)
        // Nulo solo si el teléfono ya no tiene bloqueo: entonces no hay nada que confirmar.
        if (intent == null) onUnlocked() else launchCredentialScreen(intent)
    }
}
