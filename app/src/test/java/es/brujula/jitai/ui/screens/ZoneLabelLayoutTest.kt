package es.brujula.jitai.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Medidas en dp, como en ZonesScreen: lienzo de 296 de alto con 24 reservados para el texto del
 * pie y etiquetas de 11 sp (unos 5,3 dp por letra y 15 de alto).
 */
class ZoneLabelLayoutTest {

    private val gap = 11f
    private val pointRadius = 8.5f
    private val edge = 8f
    private val pointClearance = 10f
    private val labelClearance = 4f

    // Mismos espacios que los datos de demostración (DemoSeed).
    private val sampleNames = listOf(
        "Paseo del parque",
        "Casa de un amigo",
        "Zona de ocio nocturno",
        "Entorno de madrugada"
    )
    private val sampleRelative = listOf(
        Offset(-0.42f, -0.34f),
        Offset(0.36f, -0.22f),
        Offset(0.16f, 0.28f),
        Offset(-0.28f, 0.44f)
    )

    private class Lienzo(width: Float) {
        val canvas = Size(width, 296f)
        val labelCanvas = Size(width, 296f - 24f)
        val center = Offset(width / 2f, 148f)
        val maxR = canvas.minDimension * 0.42f
        fun at(relative: Offset) = Offset(center.x + relative.x * maxR, center.y + relative.y * maxR)
    }

    private fun labelSize(name: String) = Size(name.length * 5.3f, 15f)

    private fun place(map: Lienzo, points: List<Offset>, sizes: List<Size>) = placeZoneLabels(
        points = points,
        labelSizes = sizes,
        canvas = map.labelCanvas,
        obstacles = listOf(map.center),
        gap = gap,
        pointRadius = pointRadius,
        edge = edge,
        pointClearance = pointClearance,
        labelClearance = labelClearance
    )

    @Test
    fun `una etiqueta sola va centrada debajo de su punto`() {
        val map = Lienzo(370f)
        val point = map.at(Offset(-0.42f, -0.34f))
        val label = labelSize("Paseo del parque")

        val result = place(map, listOf(point), listOf(label)).single()

        assertEquals(point.x - label.width / 2f, result.x, 0.01f)
        assertEquals(point.y + gap, result.y, 0.01f)
    }

    @Test
    fun `con los espacios de ejemplo cada nombre se lee como el de su punto`() {
        // 370 dp es el lienzo en un teléfono grande; 320, en uno estrecho de 360 dp.
        for (width in listOf(370f, 320f, 300f)) {
            val map = Lienzo(width)
            val points = sampleRelative.map(map::at)
            val sizes = sampleNames.map(::labelSize)

            val rects = place(map, points, sizes).mapIndexed { i, topLeft -> Rect(topLeft, sizes[i]) }

            for (i in rects.indices) {
                val own = rects[i].distanceTo(points[i])
                assertTrue("$width dp: «${sampleNames[i]}» tapa su punto", own >= pointRadius)
                for (j in rects.indices) {
                    if (i == j) continue
                    assertFalse("$width dp: «${sampleNames[i]}» pisa otra", rects[i].overlaps(rects[j]))
                    assertTrue(
                        "$width dp: «${sampleNames[i]}» parece de «${sampleNames[j]}»",
                        rects[i].distanceTo(points[j]) >= own + pointClearance
                    )
                }
                assertFalse(
                    "$width dp: «${sampleNames[i]}» tapa el centro",
                    rects[i].inflate(pointClearance).contains(map.center)
                )
                assertTrue(rects[i].bottom <= map.labelCanvas.height - edge + 0.01f)
            }
        }
    }

    @Test
    fun `con los datos de ejemplo la de ocio nocturno no cae sobre el punto de madrugada`() {
        // Debajo del punto naranja la etiqueta queda encima del rojo; tiene que irse a la derecha.
        val map = Lienzo(370f)
        val points = sampleRelative.map(map::at)
        val sizes = sampleNames.map(::labelSize)
        val ocio = points[2]

        val result = place(map, points, sizes)[2]

        assertTrue("Debería ir a la derecha del punto naranja", result.x > ocio.x)
        assertEquals(ocio.y - sizes[2].height / 2f, result.y, 0.01f)
    }

    @Test
    fun `una etiqueta no se queda junto a otro punto aunque no llegue a tocarlo`() {
        // Lo que pasaba en el mapa: la etiqueta no tapaba el otro punto, pero quedaba a pocos dp
        // y parecía suya.
        val map = Lienzo(370f)
        val point = Offset(185f, 100f)
        val neighbour = Offset(240f, 118f)
        val sizes = listOf(Size(100f, 15f), Size(40f, 15f))
        val below = Rect(Offset(point.x - 50f, point.y + gap), sizes[0])
        assertFalse("El caso solo vale si debajo no tapa al vecino", below.contains(neighbour))
        assertTrue(below.distanceTo(neighbour) < pointClearance)

        val result = place(map, listOf(point, neighbour), sizes)[0]

        assertEquals("Debería subir encima", Offset(135f, point.y - gap - 15f), result)
    }

    @Test
    fun `si debajo hay otro punto la etiqueta se mueve`() {
        val map = Lienzo(370f)
        val upper = map.at(Offset(0f, 0.3f))
        val lower = Offset(upper.x - 34f, upper.y + 17f)
        val sizes = listOf(Size(95f, 15f), Size(95f, 15f))

        val result = place(map, listOf(upper, lower), sizes)

        assertTrue("Debería dejar de estar debajo", result[0].y != upper.y + gap)
        assertFalse(Rect(result[0], sizes[0]).overlaps(Rect(result[1], sizes[1])))
    }

    @Test
    fun `al ajustarla al borde la etiqueta no tapa su propio punto`() {
        val map = Lienzo(320f)
        // Abajo a la derecha: debajo y a la derecha, ajustadas al borde, caerían encima del punto.
        val point = Offset(map.canvas.width - 14f, 255f)
        val label = labelSize("Zona de ocio nocturno")

        val rect = Rect(place(map, listOf(point), listOf(label)).single(), label)

        assertTrue(rect.distanceTo(point) >= pointRadius)
        assertTrue("Debería subir encima del punto", rect.bottom < point.y)
        assertTrue(rect.right <= map.canvas.width - edge + 0.01f)
    }

    @Test
    fun `las etiquetas no se salen del lienzo ni bajan al texto del pie`() {
        val map = Lienzo(370f)
        val corners = listOf(Offset(2f, 2f), Offset(map.canvas.width - 2f, map.canvas.height - 2f))
        val sizes = listOf(Size(90f, 15f), Size(90f, 15f))

        place(map, corners, sizes).forEachIndexed { i, topLeft ->
            assertTrue(topLeft.x >= edge && topLeft.y >= edge)
            assertTrue(topLeft.x + sizes[i].width <= map.canvas.width - edge + 0.01f)
            assertTrue(topLeft.y + sizes[i].height <= map.labelCanvas.height - edge + 0.01f)
        }
    }

    @Test
    fun `sin hueco que se lea bien se queda debajo`() {
        val crowded = Size(60f, 60f)
        val point = Offset(30f, 30f)
        val result = placeZoneLabels(
            points = listOf(point, Offset(10f, 50f), Offset(50f, 10f)),
            labelSizes = listOf(Size(40f, 10f), Size(1f, 1f), Size(1f, 1f)),
            canvas = crowded,
            gap = 5f,
            pointRadius = 2f,
            edge = 0f,
            pointClearance = 30f,
            labelClearance = 0f
        )
        assertEquals(Offset(10f, 35f), result[0])
    }

    @Test
    fun `si todas las posiciones pisan otra etiqueta se queda debajo`() {
        val map = Lienzo(370f)
        // La primera etiqueta, enorme, cubre todo alrededor del segundo punto.
        val points = listOf(Offset(100f, 100f), Offset(108f, 150f))
        val sizes = listOf(Size(200f, 100f), Size(20f, 10f))

        val result = place(map, points, sizes)

        assertEquals(Offset(98f, 150f + gap), result[1])
    }

    @Test
    fun `la distancia a un rectángulo es la del borde más cercano`() {
        val rect = Rect(10f, 10f, 20f, 20f)

        assertEquals(0f, rect.distanceTo(Offset(15f, 15f)), 0.001f)
        assertEquals(5f, rect.distanceTo(Offset(25f, 15f)), 0.001f)
        assertEquals(5f, rect.distanceTo(Offset(24f, 23f)), 0.001f)
    }
}
