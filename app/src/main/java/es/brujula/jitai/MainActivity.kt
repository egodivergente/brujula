package es.brujula.jitai

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaTheme
import es.brujula.jitai.core.jitai.BrujulaNotifier
import es.brujula.jitai.core.privacy.DeviceUnlock
import es.brujula.jitai.core.privacy.isDeviceSecure
import es.brujula.jitai.ui.BrujulaViewModel
import es.brujula.jitai.ui.navigation.BrujulaAppShell
import es.brujula.jitai.ui.screens.LockScreen

class MainActivity : ComponentActivity() {

    private val viewModel: BrujulaViewModel by viewModels {
        BrujulaViewModel.Factory((application as BrujulaApp).repository)
    }

    private var pendingOpenDestination by mutableStateOf<String?>(null)

    /** Solo en compilaciones de depuración: permite capturas para documentar la app. */
    private var capturesAllowedForTooling = false

    private var unlockProblem by mutableStateOf<String?>(null)

    private val credentialScreen =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) onUnlocked()
        }

    private val deviceUnlock by lazy {
        DeviceUnlock(
            activity = this,
            launchCredentialScreen = { credentialScreen.launch(it) },
            onUnlocked = ::onUnlocked,
            onProblem = { unlockProblem = it }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        capturesAllowedForTooling = savedInstanceState?.getBoolean(STATE_CAPTURES_ALLOWED) ?: false
        // Protegida hasta conocer el ajuste: si algo falla, falla del lado de la privacidad.
        applyScreenShield(enabled = true)

        if (savedInstanceState == null) {
            // Solo al llegar de nuevo: al girar la pantalla no se vuelve a navegar.
            consumeLaunchIntent(intent)
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(state.settings.screenShieldEnabled) {
                applyScreenShield(state.settings.screenShieldEnabled)
            }
            // Guarda pantalla y borradores mientras el bloqueo los tapa.
            val shellState = rememberSaveableStateHolder()
            BrujulaTheme(
                themePreference = state.settings.themePreference,
                largeText = state.settings.largeTextEnabled,
                hapticsEnabled = state.settings.hapticsEnabled
            ) {
                val locked = viewModel.appLock.needsUnlock(
                    lockEnabled = state.settings.appLockEnabled,
                    deviceSecure = { isDeviceSecure(this) }
                )
                when {
                    // Hasta leer lo guardado no se sabe si hay bloqueo: no se enseña nada.
                    !state.isLoaded -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(BrujulaDesign.colors.canvas)
                    )

                    locked -> {
                        val title = if (state.settings.discreetModeEnabled) "Orientación" else "Brújula"
                        LockScreen(
                            appTitle = title,
                            problem = unlockProblem,
                            onAskUnlock = {
                                unlockProblem = null
                                deviceUnlock.ask(title)
                            }
                        )
                    }

                    // Si un aviso pedía una pantalla concreta, espera aquí a que se desbloquee.
                    else -> shellState.SaveableStateProvider(SHELL_KEY) {
                        BrujulaAppShell(
                            viewModel = viewModel,
                            initialDestination = pendingOpenDestination,
                            onDestinationConsumed = { pendingOpenDestination = null }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.appLock.onReturn(SystemClock.elapsedRealtime())
    }

    override fun onStop() {
        super.onStop()
        // Girar la pantalla también pasa por aquí, y eso no es irse.
        if (!isChangingConfigurations) viewModel.appLock.onLeave(SystemClock.elapsedRealtime())
    }

    private fun onUnlocked() {
        unlockProblem = null
        viewModel.appLock.markUnlocked()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeLaunchIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_CAPTURES_ALLOWED, capturesAllowedForTooling)
    }

    private fun consumeLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (BuildConfig.DEBUG && intent.getBooleanExtra(EXTRA_ALLOW_SCREENSHOTS, false)) {
            capturesAllowedForTooling = true
            applyScreenShield(viewModel.uiState.value.settings.screenShieldEnabled)
        }
        pendingOpenDestination = intent.getStringExtra(BrujulaNotifier.EXTRA_OPEN_DESTINATION)
        if (intent.getBooleanExtra(BrujulaNotifier.EXTRA_REEVALUATION, false)) {
            // El aviso de los 20 minutos abre el check-in como «¿cómo sigue todo?».
            viewModel.enterReevaluationMode(true)
        }
    }

    /**
     * Con la protección activa, el contenido no aparece en la miniatura de «recientes» ni en
     * capturas o grabaciones de pantalla.
     */
    private fun applyScreenShield(enabled: Boolean) {
        if (enabled && !capturesAllowedForTooling) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private companion object {
        const val SHELL_KEY = "shell"
        const val EXTRA_ALLOW_SCREENSHOTS = "allow_screenshots"
        const val STATE_CAPTURES_ALLOWED = "captures_allowed"
    }
}
