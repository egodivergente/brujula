package es.brujula.jitai.core.jitai

import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiTriggerSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DecisionNarrativeTest {

    private fun record(
        kind: JitaiActionKind,
        response: String = JitaiDecisionRecord.RESPONSE_PENDING,
        notified: Boolean = false,
        trace: String = "v1: dentro de tu margen habitual."
    ) = JitaiDecisionRecord(
        timestampMillis = 1_797_000_000_000,
        triggerSource = JitaiTriggerSource.EMA_COMPLETED,
        actionKind = kind,
        headline = "Titular",
        explanation = "Explicación",
        ruleTrace = trace,
        wasNotified = notified,
        userResponse = response
    )

    @Test
    fun `cada accion del motor tiene su frase y ninguna se repite`() {
        val phrases = JitaiActionKind.entries.map { DecisionNarrative.whatItDid(it) }

        assertTrue(phrases.all { it.isNotBlank() })
        assertEquals(phrases.size, phrases.toSet().size)
    }

    @Test
    fun `el tono humano es solo para el segundo escalon`() {
        assertEquals(
            listOf(JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT),
            JitaiActionKind.entries.filter { DecisionNarrative.tone(it) == DecisionTone.HUMAN }
        )
        assertEquals(DecisionTone.SILENT, DecisionNarrative.tone(JitaiActionKind.SUPPRESSED_BY_RULE))
    }

    @Test
    fun `lo que no pedia nada no tiene respuesta`() {
        assertNull(DecisionNarrative.answer(record(JitaiActionKind.NONE)))
        assertNull(
            DecisionNarrative.answer(
                record(JitaiActionKind.SUPPRESSED_BY_RULE, JitaiDecisionRecord.RESPONSE_ACCEPTED)
            )
        )
    }

    @Test
    fun `cada respuesta guardada se cuenta con palabras`() {
        val kind = JitaiActionKind.CHOOSE_COPING_OR_HUMAN

        assertEquals("Aceptada", DecisionNarrative.answer(record(kind, JitaiDecisionRecord.RESPONSE_ACCEPTED)))
        assertEquals("Descartada", DecisionNarrative.answer(record(kind, JitaiDecisionRecord.RESPONSE_DISMISSED)))
        assertEquals("Sin respuesta", DecisionNarrative.answer(record(kind, JitaiDecisionRecord.RESPONSE_PENDING)))
        assertTrue(
            DecisionNarrative.answer(record(kind, JitaiDecisionRecord.RESPONSE_SNOOZED_4H)).orEmpty().contains("4 h")
        )
        assertNull(DecisionNarrative.answer(record(kind, "ALGO_DE_OTRA_VERSION")))
    }

    @Test
    fun `el canal distingue el aviso de lo que se queda en la app`() {
        assertEquals("Con aviso", DecisionNarrative.channel(record(JitaiActionKind.INVITE_NEUTRAL_CHECKIN, notified = true)))
        assertEquals("Solo dentro de la app", DecisionNarrative.channel(record(JitaiActionKind.INVITE_NEUTRAL_CHECKIN)))
    }

    @Test
    fun `la traza se parte en una frase por linea`() {
        val lines = DecisionNarrative.traceLines(
            record(
                JitaiActionKind.CHOOSE_COPING_OR_HUMAN,
                trace = "v1 experimental: impulso 8/10 (\u22657) o margen 3/10 (\u22643) · disponible y sin conducir."
            )
        )

        assertEquals(
            listOf("v1 experimental: impulso 8/10 (\u22657) o margen 3/10 (\u22643)", "disponible y sin conducir."),
            lines
        )
    }
}
