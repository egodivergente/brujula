package es.brujula.jitai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.designsystem.EditorialSerif
import es.brujula.jitai.core.model.CompassBearingState
import es.brujula.jitai.core.model.CompassReading
import es.brujula.jitai.ui.components.LivingCompassCanvas

/**
 * Lo primero que se ve, una sola vez: qué es esto, en tres frases, y la invitación a verlo
 * funcionar en un minuto.
 */
@Composable
fun WelcomeScreen(
    onStartTour: () -> Unit,
    onEnter: () -> Unit
) {
    // Tres bloques repartidos en el alto de la pantalla (arriba la portada, abajo la letra
    // pequeña); si no caben, se desplaza.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StageGradient)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 26.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            WelcomeHero()
            WelcomeBody(onStartTour = onStartTour, onEnter = onEnter)
            Text(
                text = "Prototipo de demostración. Los datos que verás son inventados. No es un " +
                    "producto sanitario ni sustituye la atención profesional.",
                style = MaterialTheme.typography.bodySmall,
                color = StageMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 18.dp)
            )
        }
    }
}

@Composable
private fun WelcomeHero() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(12.dp))
        LivingCompassCanvas(
            bearingState = CompassBearingState.SERENE_HORIZON,
            reading = WelcomeReading,
            diameter = 188.dp
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Brújula",
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = EditorialSerif),
            color = StageIvory
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Apoyo justo a tiempo para cuidarse en el chemsex.",
            style = MaterialTheme.typography.bodyLarge,
            color = StageBody,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun WelcomeBody(onStartTour: () -> Unit, onEnter: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(26.dp))

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            WelcomePoint(
                icon = Icons.Outlined.Lock,
                title = "Todo ocurre en el teléfono",
                body = "Sin cuenta, sin nube y sin permiso de Internet."
            )
            WelcomePoint(
                icon = Icons.Outlined.Visibility,
                title = "Decide con reglas a la vista",
                body = "Cada sugerencia enseña la regla que la produjo. No hay caja negra."
            )
            WelcomePoint(
                icon = Icons.Outlined.Favorite,
                title = "Acompaña, no vigila",
                body = "Hecha desde la enfermería: como mucho dos avisos al día y, si hace falta, una persona antes que una pantalla."
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        StagePill(text = "Ver cómo funciona · 1 min", filled = true, onClick = onStartTour)
        Spacer(modifier = Modifier.height(4.dp))
        TextButton(onClick = onEnter) {
            Text("Entrar directamente", color = StageBody)
        }
    }
}

/** Una brújula en calma para la portada: bastante margen, poco impulso. */
private val WelcomeReading = CompassReading(
    marginFraction = 0.8f,
    impulseFraction = 0.2f,
    leanDeg = -0.6f * CompassReading.MAX_LEAN_DEG,
    hasData = false
)

@Composable
private fun WelcomePoint(icon: ImageVector, title: String, body: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = StageJade,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = StageIvory
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = StageBody
            )
        }
    }
}
