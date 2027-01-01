package es.brujula.jitai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.brujula.jitai.BuildConfig
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaEditorialHeader
import es.brujula.jitai.core.designsystem.BrujulaGhostButton
import es.brujula.jitai.core.designsystem.BrujulaPrimaryButton
import es.brujula.jitai.core.designsystem.BrujulaSurface

@Composable
fun AboutScreen(
    onOpenTour: () -> Unit,
    onOpenDesign: () -> Unit,
    onOpenWhy: () -> Unit
) {
    val colors = BrujulaDesign.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrujulaEditorialHeader(
            title = "Acerca de",
            subtitle = "Qué es Brújula, qué no es y cómo trata lo que le cuentas."
        )

        AboutBlock(
            title = "Qué es",
            body = "Un prototipo de intervención adaptativa justo a tiempo (JITAI) para ayudar " +
                "a no consumir cuando aparece el impulso, también en contextos de chemsex. " +
                "El deseo sexual se registra aparte y no activa avisos."
        )
        AboutBlock(
            title = "Qué no es",
            body = "No es un producto sanitario, no diagnostica y no sustituye a tu equipo de salud. " +
                "No se ha evaluado en un ensayo. Ante una urgencia, llama al 112."
        )
        AboutBlock(
            title = "Tus datos",
            body = "Todo se guarda en este teléfono. La app no pide permiso de Internet, así que no " +
                "puede enviar nada a ningún sitio. El resumen para enfermería solo sale si lo compartes tú."
        )

        AboutBlock(
            title = "Del prototipo al piloto",
            body = "En el recorrido puedes probar el registro, la pausa, la reevaluación y el " +
                "resumen que compartirías con enfermería. El registro es voluntario. El seguimiento " +
                "clínico de doce semanas pertenece a la propuesta original: en esta demo no hay " +
                "un centro conectado ni un equipo que vigile o responda. El pulso y el uso nocturno " +
                "del móvil tampoco se recogen."
        )

        BrujulaPrimaryButton(
            text = "Ver cómo funciona · 1 min",
            icon = Icons.Outlined.PlayArrow,
            onClick = onOpenTour,
            modifier = Modifier.fillMaxWidth()
        )
        BrujulaGhostButton(
            text = "Diseño y evidencia",
            icon = Icons.AutoMirrored.Outlined.MenuBook,
            onClick = onOpenDesign,
            modifier = Modifier.fillMaxWidth()
        )
        BrujulaGhostButton(
            text = "Por qué decide lo que decide",
            icon = Icons.Outlined.Visibility,
            onClick = onOpenWhy,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Versión ${BuildConfig.VERSION_NAME} · Licencia MIT\n" +
                "Diseño y desarrollo: Vidal Domínguez Rodríguez, enfermero.\n" +
                "Los nombres, centros y lugares que aparecen son de ejemplo.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted
        )

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun AboutBlock(title: String, body: String) {
    val colors = BrujulaDesign.colors
    BrujulaSurface(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )
    }
}
