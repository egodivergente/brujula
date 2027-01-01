package es.brujula.jitai.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.hypot

/**
 * Coloca las etiquetas del mapa de espacios de modo que cada nombre se lea como el de su punto.
 *
 * Para cada punto prueba, por orden, debajo, a la derecha, encima y a la izquierda, y se queda con
 * la primera posición que cumple todo esto:
 * - no pisa una etiqueta ya colocada;
 * - no tapa su propio punto, de radio [pointRadius] (puede pasar al ajustarla al borde);
 * - queda claramente más cerca de su punto que de cualquier otro, con [pointClearance] de margen;
 * - deja libres los [obstacles] (el «tú» del centro).
 *
 * Si ninguna lo cumple, la primera que al menos no pise otra etiqueta; si tampoco, la de debajo.
 * Devuelve la esquina superior izquierda de cada etiqueta, dentro del lienzo siempre que la
 * etiqueta quepa en él (si es más ancha, queda pegada al margen izquierdo).
 *
 * @param points centro de cada punto, en el mismo orden que [labelSizes].
 * @param canvas zona donde pueden ir las etiquetas.
 * @param obstacles otros puntos que las etiquetas no deben tapar.
 * @param gap distancia entre el centro del punto y la etiqueta; mayor que [pointRadius].
 * @param pointRadius radio del punto dibujado, el más grande (seleccionado).
 * @param edge margen mínimo con el borde del lienzo.
 * @param pointClearance margen con los demás puntos, además de la distancia a su propio punto.
 * @param labelClearance separación mínima entre dos etiquetas.
 */
internal fun placeZoneLabels(
    points: List<Offset>,
    labelSizes: List<Size>,
    canvas: Size,
    obstacles: List<Offset> = emptyList(),
    gap: Float,
    pointRadius: Float,
    edge: Float,
    pointClearance: Float,
    labelClearance: Float
): List<Offset> {
    require(points.size == labelSizes.size) { "Un tamaño de etiqueta por punto" }
    val placed = ArrayList<Rect>(points.size)
    val sideGap = gap * 1.25f

    return points.mapIndexed { index, point ->
        val label = labelSizes[index]
        val candidates = listOf(
            Offset(point.x - label.width / 2f, point.y + gap),
            Offset(point.x + sideGap, point.y - label.height / 2f),
            Offset(point.x - label.width / 2f, point.y - gap - label.height),
            Offset(point.x - sideGap - label.width, point.y - label.height / 2f)
        ).map { clampInside(it, label, canvas, edge) }

        val otherPoints = points.filterIndexed { i, _ -> i != index }
        fun clearOfLabels(rect: Rect) = placed.none { rect.overlaps(it.inflate(labelClearance)) }
        fun readsAsOwn(rect: Rect): Boolean {
            val own = rect.distanceTo(point)
            if (own < pointRadius) return false
            return otherPoints.all { rect.distanceTo(it) >= own + pointClearance } &&
                obstacles.none { rect.inflate(pointClearance).contains(it) }
        }

        val rects = candidates.map { Rect(it, label) }
        val chosen = rects.indexOfFirst { clearOfLabels(it) && readsAsOwn(it) }
            .takeIf { it >= 0 }
            ?: rects.indexOfFirst { clearOfLabels(it) }.takeIf { it >= 0 }
            ?: 0

        placed += rects[chosen]
        candidates[chosen]
    }
}

/** Distancia del punto al borde más cercano del rectángulo; 0 si está dentro. */
internal fun Rect.distanceTo(point: Offset): Float {
    val dx = maxOf(left - point.x, 0f, point.x - right)
    val dy = maxOf(top - point.y, 0f, point.y - bottom)
    return hypot(dx, dy)
}

private fun clampInside(topLeft: Offset, label: Size, canvas: Size, edge: Float): Offset {
    val maxX = maxOf(edge, canvas.width - label.width - edge)
    val maxY = maxOf(edge, canvas.height - label.height - edge)
    return Offset(topLeft.x.coerceIn(edge, maxX), topLeft.y.coerceIn(edge, maxY))
}
