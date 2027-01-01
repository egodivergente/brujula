package es.brujula.jitai.core.demo

import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** El recorrido no es un vídeo: lo que enseña lo decide el motor. Aquí se comprueba qué decide. */
class TourScriptTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val now = LocalDateTime.parse("2026-12-25T10:00:00").atZone(madrid).toInstant().toEpochMilli()
    private val tour = TourScript.build(now, madrid)

    private fun decisionOf(tour: Tour, visual: TourVisual): JitaiDecisionRecord =
        requireNotNull(tour.beats.first { it.visual == visual }.decision)

    @Test
    fun `son ocho escenas y duran un minuto`() {
        assertEquals(TourVisual.entries.toList(), tour.beats.map { it.visual })
        assertEquals(60_000L, tour.beats.size * TourScript.BEAT_MILLIS)
        tour.beats.forEach {
            assertTrue(it.clock.isNotBlank() && it.title.isNotBlank() && it.body.isNotBlank())
        }
    }

    @Test
    fun `ante un momento intenso el motor ofrece elegir`() {
        val decision = decisionOf(tour, TourVisual.DECISION)

        assertEquals(JitaiActionKind.CHOOSE_COPING_OR_HUMAN, decision.actionKind)
        assertTrue(decision.ruleTrace.contains("impulso 8/10"))
    }

    @Test
    fun `a los veinte minutos invita a volver a sentir con aviso`() {
        val decision = decisionOf(tour, TourVisual.NOTIFICATION)

        assertEquals(JitaiActionKind.INVITE_CRAVING_REEVALUATION, decision.actionKind)
        assertTrue(decision.wasNotified)
    }

    @Test
    fun `si el impulso afloja no escala y anota el cambio`() {
        val decision = decisionOf(tour, TourVisual.REEVALUATION)

        assertEquals(JitaiActionKind.OFFER_PLANNED_ALTERNATIVE, decision.actionKind)
        assertTrue(decision.ruleTrace.contains("impulso 8\u21924"))
    }

    @Test
    fun `si no afloja pone por delante a una persona`() {
        assertEquals(
            JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT,
            decisionOf(tour, TourVisual.HUMAN).actionKind
        )
    }

    @Test
    fun `cuenta lo mismo en cualquier zona horaria`() {
        listOf("America/Bogota", "Asia/Tokyo", "Pacific/Auckland", "UTC").forEach { zone ->
            val elsewhere = TourScript.build(now, ZoneId.of(zone))

            assertTrue(zone, decisionOf(elsewhere, TourVisual.NOTIFICATION).wasNotified)
            assertEquals(zone, 7, elsewhere.outcome.pairs)
        }
    }

    @Test
    fun `las cifras del final salen de la semilla`() {
        assertEquals(7, tour.outcome.pairs)
        assertEquals(27, tour.summary.totalCheckInsCompleted)
        assertEquals(7, tour.summary.proximalOutcome?.reevaluationsCompleted)
        assertEquals(6, tour.summary.proximalOutcome?.timesCravingEased)
    }
}
