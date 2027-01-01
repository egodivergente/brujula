package es.brujula.jitai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaPrimaryButton
import es.brujula.jitai.core.designsystem.EditorialSerif
import es.brujula.jitai.ui.components.CompassMark
import es.brujula.jitai.ui.components.CrisisLines
import es.brujula.jitai.ui.components.dialNumber

/**
 * Lo que se ve con el bloqueo activo. No cuenta de qué va la app, y los teléfonos de ayuda
 * funcionan sin identificarse: nadie tiene que acordarse de un PIN para pedir auxilio.
 */
@Composable
fun LockScreen(
    appTitle: String,
    problem: String?,
    onAskUnlock: () -> Unit
) {
    val colors = BrujulaDesign.colors
    val context = LocalContext.current

    // Se pide sola una vez. Si se cierra, espera al botón en lugar de insistir.
    var alreadyAsked by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (!alreadyAsked) {
            alreadyAsked = true
            onAskUnlock()
        }
        onPauseOrDispose { }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1f))
        CompassMark(size = 56.dp)
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = appTitle,
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = EditorialSerif),
            color = colors.inkPrimary
        )
        if (!problem.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = problem,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(28.dp))
        BrujulaPrimaryButton(
            text = "Desbloquear",
            icon = Icons.Outlined.LockOpen,
            onClick = onAskUnlock,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = { dialNumber(context, CrisisLines.EMERGENCIES) }) {
                Text("Urgencias ${CrisisLines.EMERGENCIES}", color = colors.coralAccent)
            }
            TextButton(onClick = { dialNumber(context, CrisisLines.SUICIDE_PREVENTION) }) {
                Text("Línea ${CrisisLines.SUICIDE_PREVENTION}", color = colors.coralAccent)
            }
        }
    }
}
