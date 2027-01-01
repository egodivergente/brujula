package es.brujula.jitai.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** La aguja de Inicio: se inclina hacia lo que pesa más y no mira el deseo. */
class CompassReadingTest {

    private fun checkIn(craving: Int, control: Int, desire: Int = 5) = EmaCheckIn(
        timestampMillis = 1_797_000_000_000,
        mood = 5,
        craving = craving,
        sexualDesire = desire,
        perceivedControl = control,
        availableForSupport = true,
        isDriving = false
    )

    @Test
    fun `sin registros la aguja apunta al norte`() {
        val reading = CompassReading.of(null)

        assertFalse(reading.hasData)
        assertEquals(0f, reading.leanDeg, 0f)
        assertEquals(CompassReading.NEUTRAL, reading)
    }

    @Test
    fun `con mas margen que impulso se inclina hacia el margen`() {
        val reading = CompassReading.of(checkIn(craving = 2, control = 8))

        assertTrue(reading.hasData)
        assertEquals(-36f, reading.leanDeg, 0.01f)
        assertEquals(0.8f, reading.marginFraction, 0.001f)
        assertEquals(0.2f, reading.impulseFraction, 0.001f)
    }

    @Test
    fun `con mas impulso que margen se inclina hacia el impulso`() {
        assertEquals(42f, CompassReading.of(checkIn(craving = 9, control = 2)).leanDeg, 0.01f)
    }

    @Test
    fun `empatados queda en el centro`() {
        assertEquals(0f, CompassReading.of(checkIn(craving = 5, control = 5)).leanDeg, 0f)
    }

    @Test
    fun `el deseo no mueve la aguja`() {
        assertEquals(
            CompassReading.of(checkIn(craving = 6, control = 4, desire = 0)),
            CompassReading.of(checkIn(craving = 6, control = 4, desire = 10))
        )
    }

    @Test
    fun `nunca pasa del tope ni con valores fuera de escala`() {
        for (craving in -3..14) {
            for (control in -3..14) {
                val reading = CompassReading.of(checkIn(craving, control))
                assertTrue(abs(reading.leanDeg) <= CompassReading.MAX_LEAN_DEG + 0.001f)
                assertTrue(reading.marginFraction in 0f..1f)
                assertTrue(reading.impulseFraction in 0f..1f)
            }
        }
        assertEquals(CompassReading.MAX_LEAN_DEG, CompassReading.of(checkIn(craving = 15, control = -3)).leanDeg, 0.001f)
    }
}
