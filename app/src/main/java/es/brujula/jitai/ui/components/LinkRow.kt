package es.brujula.jitai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.designsystem.BrujulaDesign

/**
 * Una fila que lleva a otra pantalla: título, una línea de contexto y una flecha discreta.
 * Pensada para ir dentro de una tarjeta, sola o apilada con otras.
 */
@Composable
internal fun BrujulaLinkRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showTopDivider: Boolean = false
) {
    val colors = BrujulaDesign.colors
    val haptics = BrujulaDesign.haptics

    if (showTopDivider) {
        HorizontalDivider(color = colors.borderHairline.copy(alpha = 0.45f), thickness = 0.6.dp)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) {
                haptics.click()
                onClick()
            }
            .heightIn(min = 56.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.jadePrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        val chevron = colors.inkMuted
        Canvas(modifier = Modifier.size(width = 7.dp, height = 12.dp)) {
            val stroke = 1.6.dp.toPx()
            val tip = Offset(size.width, size.height / 2f)
            drawLine(chevron, Offset(0f, 0f), tip, stroke, StrokeCap.Round)
            drawLine(chevron, tip, Offset(0f, size.height), stroke, StrokeCap.Round)
        }
    }
}
