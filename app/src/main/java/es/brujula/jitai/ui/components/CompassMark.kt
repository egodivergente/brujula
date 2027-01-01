package es.brujula.jitai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.designsystem.BrujulaDesign

/** La marca: un aro y una aguja. Decorativa, no se anuncia a los lectores de pantalla. */
@Composable
internal fun CompassMark(size: Dp = 22.dp) {
    val needleColor = BrujulaDesign.colors.jadePrimary
    val ringColor = BrujulaDesign.colors.borderStrong
    Canvas(modifier = Modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val stroke = this.size.minDimension / 22f
        val r = this.size.minDimension / 2f - stroke
        drawCircle(
            color = ringColor.copy(alpha = 0.7f),
            radius = r,
            center = c,
            style = Stroke(width = stroke)
        )
        val needle = Path().apply {
            moveTo(c.x, c.y - r * 0.72f)
            lineTo(c.x + r * 0.22f, c.y)
            lineTo(c.x, c.y + r * 0.72f)
            lineTo(c.x - r * 0.22f, c.y)
            close()
        }
        drawPath(path = needle, color = needleColor)
    }
}
