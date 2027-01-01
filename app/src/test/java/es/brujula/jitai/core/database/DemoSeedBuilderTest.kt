package es.brujula.jitai.core.database

import es.brujula.jitai.core.data.Adherence
import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.jitai.NoticeUtility
import es.brujula.jitai.core.jitai.NoticeUtilitySummary
import es.brujula.jitai.core.jitai.OutcomeTrend
import es.brujula.jitai.core.jitai.ProximalOutcomeSummary
import es.brujula.jitai.core.jitai.ProximalOutcomes
import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.SubstanceContextTag
import es.brujula.jitai.core.model.ZoneCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Lo que ve quien instala la app sale de aquí. Estas pruebas fijan la historia que cuenta
 * (para que el README pueda citar sus cifras) y que no se rompa según la hora de instalación.
 */
class DemoSeedBuilderTest {

    private val madrid = ZoneId.of("Europe/Madrid")

    private fun at(local: String): Long =
        LocalDateTime.parse(local).atZone(madrid).toInstant().toEpochMilli()

    private val aMorning = at("2026-12-25T10:00:00")

    /** Horas de instalación incómodas: recién pasada la medianoche y junto a los cambios de hora. */
    private val installMoments = listOf(
        aMorning,
        at("2026-12-25T00:10:00"),
        at("2026-03-29T12:00:00"),
        at("2026-03-30T08:00:00"),
        at("2026-10-25T23:50:00")
    )

    private fun seedAt(now: Long): DemoSeed = DemoSeedBuilder.build(now, madrid)

    private fun outcomeOf(seed: DemoSeed): ProximalOutcomeSummary = ProximalOutcomes.summarize(
        seed.checkIns.map { it.toDomain() },
        seed.copingSessions.map { it.toDomain() }
    )

    @Test
    fun `todo lo sembrado ha ocurrido ya`() {
        installMoments.forEach { now ->
            val seed = seedAt(now)
            val stamps = seed.checkIns.map { it.timestampMillis } +
                seed.copingSessions.map { it.timestampMillis } +
                seed.decisions.map { it.timestampMillis } +
                seed.milestones.map { it.timestampMillis }
            assertTrue("hay algo en el futuro instalando en $now", stamps.all { it < now })
        }
    }

    @Test
    fun `la historia es la misma se instale cuando se instale`() {
        installMoments.forEach { now ->
            val seed = seedAt(now)
            assertEquals(27, seed.checkIns.size)
            assertEquals(8, seed.copingSessions.size)
            // El diario «Por qué» guarda las 40 últimas decisiones: tienen que caber todas.
            assertEquals(36, seed.decisions.size)
            assertEquals(7, outcomeOf(seed).pairs)
        }
    }

    @Test
    fun `cierra el bucle siete veces y el impulso afloja en seis`() {
        val outcome = outcomeOf(seedAt(aMorning))

        assertEquals(7, outcome.pairs)
        assertEquals(6, outcome.easedCount)
        assertFalse(outcome.isAnecdotal)
        assertEquals(-2.3f, outcome.meanCravingChange, 0.001f)
        assertEquals(1.9f, outcome.meanControlChange, 0.001f)
        assertEquals(OutcomeTrend.EASED, OutcomeTrend.of(outcome.meanCravingChange))
    }

    @Test
    fun `cada recurso cuenta lo suyo`() {
        val outcome = outcomeOf(seedAt(aMorning))
        val byTool = outcome.byTool.associateBy { it.toolId }

        assertEquals(
            listOf("urge_surfing_3m", "physiological_sigh", "grounding_54321"),
            outcome.byTool.map { it.toolId }
        )
        assertEquals(2, byTool.getValue("urge_surfing_3m").uses)
        assertEquals(-3.5f, byTool.getValue("urge_surfing_3m").meanCravingChange, 0.001f)
        assertEquals(OutcomeTrend.EASED_A_LOT, byTool.getValue("urge_surfing_3m").trend)
        assertEquals(3, byTool.getValue("physiological_sigh").uses)
        assertEquals(-2.3f, byTool.getValue("physiological_sigh").meanCravingChange, 0.001f)
        assertEquals(1, byTool.getValue("grounding_54321").uses)
        assertEquals(-2.0f, byTool.getValue("grounding_54321").meanCravingChange, 0.001f)
        // Y una vez no se usó nada: el impulso se quedó igual.
        assertEquals(1, outcome.withoutTool?.uses)
        assertEquals(OutcomeTrend.SIMILAR, outcome.withoutTool?.trend)
    }

    @Test
    fun `lo ultimo es una sugerencia que sigue esperando respuesta`() {
        installMoments.forEach { now ->
            val seed = seedAt(now)
            val last = seed.decisions.last().toDomain()

            assertEquals(seed.checkIns.last().timestampMillis, last.timestampMillis)
            assertEquals(JitaiActionKind.OFFER_PLANNED_ALTERNATIVE, last.actionKind)
            assertEquals(JitaiDecisionRecord.RESPONSE_PENDING, last.userResponse)
            assertTrue(JitaiEngine.isSuggestionStillRelevant(last, now))
        }
    }

    @Test
    fun `ensena los dos escalones y el silencio a proposito`() {
        val kinds = seedAt(aMorning).decisions.map { it.toDomain().actionKind }

        assertEquals(7, kinds.count { it == JitaiActionKind.CHOOSE_COPING_OR_HUMAN })
        assertEquals(7, kinds.count { it == JitaiActionKind.INVITE_CRAVING_REEVALUATION })
        assertEquals(2, kinds.count { it == JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT })
        assertEquals(1, kinds.count { it == JitaiActionKind.SUPPRESSED_BY_RULE })
        assertEquals(1, kinds.count { it == JitaiActionKind.INVITE_NEUTRAL_CHECKIN })
    }

    @Test
    fun `lo que el motor calla no figura como contestado`() {
        val silent = seedAt(aMorning).decisions
            .map { it.toDomain() }
            .filter { it.actionKind == JitaiActionKind.NONE || it.actionKind == JitaiActionKind.SUPPRESSED_BY_RULE }

        assertTrue(silent.isNotEmpty())
        silent.forEach { assertEquals(JitaiDecisionRecord.RESPONSE_PENDING, it.userResponse) }
    }

    @Test
    fun `ningun aviso sale en horas de silencio`() {
        val settings = JitaiExperimentalSettings()
        installMoments.forEach { now ->
            val decisions = seedAt(now).decisions
            val notified = decisions.filter { it.wasNotified }

            assertTrue(notified.isNotEmpty())
            notified.forEach {
                assertFalse(
                    JitaiEngine.isWithinQuietHours(
                        it.timestampMillis,
                        settings.quietHoursStartHour,
                        settings.quietHoursEndHour,
                        madrid
                    )
                )
            }
            // Y se ve el caso contrario: una invitación de madrugada que se quedó dentro de la app.
            assertTrue(
                decisions.any {
                    it.actionKind == JitaiActionKind.INVITE_CRAVING_REEVALUATION.name && !it.wasNotified
                }
            )
        }
    }

    @Test
    fun `ningun registro de ejemplo nombra una sustancia`() {
        installMoments.forEach { now ->
            assertTrue(seedAt(now).checkIns.all { it.substanceTag == SubstanceContextTag.NONE.name })
        }
    }

    @Test
    fun `trae espacios y plan para que ninguna pantalla salga vacia`() {
        val seed = seedAt(aMorning)

        assertEquals(2, seed.zones.count { it.category == ZoneCategory.GREEN.name })
        assertEquals(1, seed.zones.count { it.category == ZoneCategory.YELLOW.name })
        assertEquals(1, seed.zones.count { it.category == ZoneCategory.RED.name })
        assertEquals(2, seed.plan.count { it.isVulnerableWindow })
        assertEquals(1, seed.milestones.size)
    }

    @Test
    fun `los avisos de la demostracion traen valoraciones variadas y uno por valorar`() {
        val decisions = seedAt(aMorning).decisions.map { it.toDomain() }

        assertEquals(
            NoticeUtilitySummary(sent = 6, useful = 3, untimely = 1, repeated = 1),
            NoticeUtility.summarize(decisions)
        )
        assertTrue(decisions.none { !it.wasNotified && it.noticeRating != null })
    }

    @Test
    fun `la demostracion llega al objetivo de dias con registro`() {
        val checkIns = seedAt(aMorning).checkIns.map { it.toDomain() }
        val since = Adherence.sinceStart(checkIns, LocalDate.of(2026, 12, 25), madrid)

        assertEquals(Adherence.SinceStart(daysWithCheckIn = 19, daysElapsed = 22), since)
        assertEquals(86, since?.percent)
    }
}
