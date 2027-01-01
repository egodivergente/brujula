package es.brujula.jitai.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.designsystem.BrujulaDesign
import es.brujula.jitai.core.designsystem.BrujulaSurface
import es.brujula.jitai.core.designsystem.BrujulaTagPill

/**
 * Teléfonos de ayuda inmediata en España. Son los únicos que la app ofrece por su cuenta:
 * - 112: emergencias (riesgo vital, intoxicación grave).
 * - 024: línea de atención a la conducta suicida del Ministerio de Sanidad (gratuita,
 *   confidencial, 24 h). https://www.sanidad.gob.es/linea024/home.htm
 */
object CrisisLines {
    const val EMERGENCIES = "112"
    const val SUICIDE_PREVENTION = "024"
}

/** Abre el marcador con el número puesto: nunca llama sola, la persona decide. */
fun dialNumber(context: Context, number: String) {
    // Sin app de teléfono (una tableta, por ejemplo) no hay a quién pasar el número.
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** Tarjeta completa para «Calma»: quién atiende cada número y cuándo usarlo. */
@Composable
fun CrisisLinesCard(modifier: Modifier = Modifier) {
    val colors = BrujulaDesign.colors
    val context = LocalContext.current

    BrujulaSurface(
        modifier = modifier,
        contentPadding = PaddingValues(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 8.dp)
    ) {
        Text(
            text = "Si ahora mismo es demasiado",
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Hay alguien al otro lado a cualquier hora. Llamar no te compromete a nada.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        CrisisLineRow(
            number = CrisisLines.SUICIDE_PREVENTION,
            title = "Ideas de hacerte daño o de no seguir",
            detail = "Línea 024 · gratuita y confidencial, 24 h",
            onClick = { dialNumber(context, CrisisLines.SUICIDE_PREVENTION) }
        )
        HorizontalDivider(color = colors.borderHairline.copy(alpha = 0.45f), thickness = 0.6.dp)
        CrisisLineRow(
            number = CrisisLines.EMERGENCIES,
            title = "Riesgo para la vida, tuya o de otra persona",
            detail = "Emergencias 112",
            onClick = { dialNumber(context, CrisisLines.EMERGENCIES) }
        )
    }
}

@Composable
private fun CrisisLineRow(
    number: String,
    title: String,
    detail: String,
    onClick: () -> Unit
) {
    val colors = BrujulaDesign.colors
    val haptics = BrujulaDesign.haptics
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "Llamar al $number"
            ) {
                haptics.click()
                onClick()
            }
            .padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Icon(
            imageVector = Icons.Outlined.Call,
            contentDescription = null,
            tint = colors.coralAccent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = number,
            style = MaterialTheme.typography.titleMedium,
            color = colors.coralAccent
        )
    }
}

/** Versión mínima para debajo de una respuesta: una línea y los dos números. */
@Composable
fun CrisisLinesInline(modifier: Modifier = Modifier) {
    val colors = BrujulaDesign.colors
    val context = LocalContext.current

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Si aparecen ideas de hacerte daño, o hay riesgo para tu vida:",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BrujulaTagPill(
                label = "Llamar al ${CrisisLines.SUICIDE_PREVENTION}",
                icon = Icons.Outlined.Call,
                selected = true,
                accentColor = colors.onCoralWash,
                washColor = colors.coralWash,
                onClick = { dialNumber(context, CrisisLines.SUICIDE_PREVENTION) }
            )
            BrujulaTagPill(
                label = "Llamar al ${CrisisLines.EMERGENCIES}",
                icon = Icons.Outlined.Call,
                selected = true,
                accentColor = colors.onCoralWash,
                washColor = colors.coralWash,
                onClick = { dialNumber(context, CrisisLines.EMERGENCIES) }
            )
        }
    }
}
