package es.brujula.jitai.core.jitai

import es.brujula.jitai.core.model.CopingSessionLog
import es.brujula.jitai.core.model.EmaCheckIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProximalOutcomesTest {

    private val minute = 60_000L
    private val t0 = 1_800_000_000_000L

    private fun checkIn(
        atMinute: Long,
        craving: Int,
        control: Int = 5,
        reevaluation: Boolean = false,
        sexualDesire: Int = 5
    ) = EmaCheckIn(
        timestampMillis = t0 + atMinute * minute,
        mood = 5,
        craving = craving,
        sexualDesire = sexualDesire,
        perceivedControl = control,
        availableForSupport = true,
        isDriving = false,
        isReevaluation = reevaluation
    )

    private fun session(atMinute: Long, toolId: String, title: String = toolId) = CopingSessionLog(
        timestampMillis = t0 + atMinute * minute,
        toolId = toolId,
        toolTitle = title,
        durationSeconds = 120
    )

    // --- Emparejar ---------------------------------------------------------------------------

    @Test
    fun `sin reevaluaciones no hay nada que contar`() {
        val summary = ProximalOutcomes.summarize(listOf(checkIn(0, craving = 8)), listOf(session(3, "breath")))

        assertTrue(summary.isEmpty)
        assertEquals(ProximalOutcomeSummary.EMPTY, summary)
    }

    @Test
    fun `la reevaluacion se empareja con el registro intenso que la origino`() {
        val origin = checkIn(0, craving = 8, control = 3)
        val followUp = checkIn(22, craving = 4, control = 6, reevaluation = true)
        val pair = ProximalOutcomes.pairs(listOf(followUp, origin), listOf(session(5, "breath"))).single()

        assertEquals(origin, pair.origin)
        assertEquals(followUp, pair.followUp)
        assertEquals(-4, pair.cravingChange)
        assertEquals(3, pair.controlChange)
        assertEquals(22, pair.minutesBetween)
        assertEquals(listOf("breath"), pair.tools.map { it.toolId })
    }

    @Test
    fun `el origen es el ultimo registro normal anterior y nunca otra reevaluacion`() {
        val checkIns = listOf(
            checkIn(0, craving = 9),
            checkIn(10, craving = 7),
            checkIn(15, craving = 6, reevaluation = true)
        )

        assertEquals(10 * minute + t0, ProximalOutcomes.findOrigin(checkIns, t0 + 30 * minute)?.timestampMillis)
    }

    @Test
    fun `pasados noventa minutos ya no es la misma ola`() {
        val checkIns = listOf(checkIn(0, craving = 9))

        assertEquals(t0, ProximalOutcomes.findOrigin(checkIns, t0 + 90 * minute)?.timestampMillis)
        assertNull(ProximalOutcomes.findOrigin(checkIns, t0 + 91 * minute))
        assertTrue(ProximalOutcomes.pairs(checkIns + checkIn(120, craving = 2, reevaluation = true), emptyList()).isEmpty())
    }

    @Test
    fun `un mismo registro no origina dos reevaluaciones`() {
        val checkIns = listOf(
            checkIn(0, craving = 9),
            checkIn(20, craving = 6, reevaluation = true),
            checkIn(40, craving = 3, reevaluation = true)
        )

        assertEquals(1, ProximalOutcomes.pairs(checkIns, emptyList()).size)
    }

    @Test
    fun `solo cuentan los recursos usados entre los dos registros`() {
        val checkIns = listOf(checkIn(0, craving = 8), checkIn(20, craving = 5, reevaluation = true))
        val sessions = listOf(
            session(-5, "before"),
            session(0, "same_instant_as_origin"),
            session(8, "breath"),
            session(20, "at_follow_up"),
            session(25, "after")
        )

        assertEquals(
            listOf("breath", "at_follow_up"),
            ProximalOutcomes.pairs(checkIns, sessions).single().tools.map { it.toolId }
        )
    }

    // --- Resumir -----------------------------------------------------------------------------

    @Test
    fun `resume por recurso y aparte las veces sin ninguno`() {
        val checkIns = listOf(
            // Con respiración: 8 → 4
            checkIn(0, craving = 8), checkIn(20, craving = 4, reevaluation = true),
            // Con respiración: 9 → 7
            checkIn(200, craving = 9), checkIn(221, craving = 7, reevaluation = true),
            // Sin nada: 8 → 8
            checkIn(400, craving = 8), checkIn(420, craving = 8, reevaluation = true)
        )
        val sessions = listOf(session(5, "breath", "Respirar"), session(205, "breath", "Respirar"))

        val summary = ProximalOutcomes.summarize(checkIns, sessions)

        assertEquals(3, summary.pairs)
        assertEquals(2, summary.easedCount)
        assertEquals(-2.0f, summary.meanCravingChange, 0.001f)
        assertTrue(summary.isAnecdotal)

        val breath = summary.byTool.single()
        assertEquals("Respirar", breath.toolTitle)
        assertEquals(2, breath.uses)
        assertEquals(-3.0f, breath.meanCravingChange, 0.001f)
        assertEquals(OutcomeTrend.EASED_A_LOT, breath.trend)

        val unaided = summary.withoutTool!!
        assertEquals(1, unaided.uses)
        assertEquals(OutcomeTrend.SIMILAR, unaided.trend)
    }

    @Test
    fun `repetir un recurso en la misma ola cuenta como una vez`() {
        val checkIns = listOf(checkIn(0, craving = 8), checkIn(20, craving = 5, reevaluation = true))
        val sessions = listOf(session(3, "breath"), session(9, "breath"), session(12, "ground"))

        val summary = ProximalOutcomes.summarize(checkIns, sessions)

        assertEquals(setOf("breath" to 1, "ground" to 1), summary.byTool.map { it.toolId to it.uses }.toSet())
        assertNull(summary.withoutTool)
    }

    @Test
    fun `primero el recurso tras el que mas afloja el impulso`() {
        val checkIns = listOf(
            checkIn(0, craving = 8), checkIn(20, craving = 7, reevaluation = true),
            checkIn(200, craving = 9), checkIn(220, craving = 3, reevaluation = true)
        )
        val sessions = listOf(session(5, "ground"), session(205, "breath"))

        assertEquals(listOf("breath", "ground"), ProximalOutcomes.summarize(checkIns, sessions).byTool.map { it.toolId })
    }

    @Test
    fun `con cinco pares deja de ser una pista suelta`() {
        val checkIns = (0 until 5).flatMap { i ->
            listOf(checkIn(i * 200L, craving = 8), checkIn(i * 200L + 20, craving = 6, reevaluation = true))
        }

        val summary = ProximalOutcomes.summarize(checkIns, emptyList())

        assertEquals(ProximalOutcomeSummary.MIN_PAIRS_FOR_PATTERN, summary.pairs)
        assertFalse(summary.isAnecdotal)
    }

    @Test
    fun `la lectura cualitativa sigue el cambio medio`() {
        assertEquals(OutcomeTrend.EASED_A_LOT, OutcomeTrend.of(-3f))
        assertEquals(OutcomeTrend.EASED, OutcomeTrend.of(-2.9f))
        assertEquals(OutcomeTrend.EASED, OutcomeTrend.of(-1f))
        assertEquals(OutcomeTrend.SIMILAR, OutcomeTrend.of(-0.9f))
        assertEquals(OutcomeTrend.SIMILAR, OutcomeTrend.of(0.9f))
        assertEquals(OutcomeTrend.ROSE, OutcomeTrend.of(1f))
    }

    @Test
    fun `el deseo sexual no interviene en el resultado`() {
        fun summaryWithDesire(desire: Int) = ProximalOutcomes.summarize(
            listOf(
                checkIn(0, craving = 8, sexualDesire = desire),
                checkIn(20, craving = 5, reevaluation = true, sexualDesire = 10 - desire)
            ),
            listOf(session(5, "breath"))
        )

        val reference = summaryWithDesire(0)
        (1..10).forEach { assertEquals(reference, summaryWithDesire(it)) }
    }
}
