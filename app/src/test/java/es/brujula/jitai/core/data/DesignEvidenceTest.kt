package es.brujula.jitai.core.data

import es.brujula.jitai.core.model.JitaiExperimentalSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que la app dice de sí misma. Aquí se vigila que no prometa más de lo que hay. */
class DesignEvidenceTest {

    private val content = DesignEvidence

    private val everyText: List<String> = buildList {
        (content.jitaiPieces + content.evaluation + content.regulation + content.ownEvidence)
            .forEach { add(it.title); add(it.body) }
        content.trace.forEach { add(it.element); add(it.inApp) }
        content.swot.forEach { point ->
            add(point.title); add(point.detail); add(point.response); add(point.indicator)
            point.inApp?.let { add(it) }
        }
        content.studies.forEach { add(it.name); add(it.design); add(it.found); add(it.limit) }
        (content.biases + content.privacy).forEach { add(it.risk); add(it.measure); add(it.pending) }
        EvidenceSource.entries.forEach { add(it.label); add(it.title) }
    }

    @Test
    fun `cada fuente de la lista se cita en algun sitio`() {
        val cited = (content.jitaiPieces + content.evaluation + content.regulation)
            .flatMap { it.sources } + content.swot.flatMap { it.sources } + content.studies.map { it.source }

        assertEquals(EvidenceSource.entries.toSet(), cited.toSet())
    }

    @Test
    fun `las fuentes van numeradas y con enlace seguro`() {
        assertEquals((1..EvidenceSource.entries.size).toList(), EvidenceSource.entries.map { it.number })
        assertEquals(EvidenceSource.entries.size, EvidenceSource.entries.map { it.url }.toSet().size)
        EvidenceSource.entries.forEach { assertTrue(it.url, it.url.startsWith("https://")) }
    }

    @Test
    fun `el dafo tiene tres puntos por cuadrante y todos se pueden seguir`() {
        SwotQuadrant.entries.forEach { quadrant ->
            assertEquals(quadrant.title, 3, content.swot.count { it.quadrant == quadrant })
        }
        content.swot.forEach {
            assertTrue(it.title, it.response.isNotBlank() && it.indicator.isNotBlank())
        }
    }

    @Test
    fun `se dice lo que falta y no solo lo que hay`() {
        BuildStatus.entries.forEach { status ->
            assertTrue(status.label, content.trace.any { it.status == status })
        }
        (content.biases + content.privacy).forEach { assertTrue(it.risk, it.pending.isNotBlank()) }
        content.studies.forEach { assertTrue(it.name, it.limit.isNotBlank()) }
        assertTrue(content.ownEvidence.title.contains("no tiene estudios propios"))
    }

    @Test
    fun `no afirma que funcione ni que cure`() {
        val claims = listOf(
            "ha demostrado", "eficaz", "clínicamente", "validada", "garantiza", "previene", "cura "
        )
        everyText.forEach { text ->
            claims.forEach { claim ->
                assertFalse("«$text» afirma «$claim»", text.contains(claim, ignoreCase = true))
            }
        }
    }

    @Test
    fun `no juzga a quien la usa`() {
        val avoided = listOf(
            "adicto", "toxicómano", "drogadicto"
        )
        everyText.forEach { text ->
            avoided.forEach { word ->
                assertFalse("«$text» dice «$word»", text.contains(word, ignoreCase = true))
            }
        }
    }

    @Test
    fun `la regla que se explica es la que aplica el motor`() {
        val rules = JitaiExperimentalSettings()
        val body = content.jitaiPieces.single { it.title == "Con qué regla" }.body

        assertTrue(body.contains("Impulso de ${rules.cravingThreshold} o más"))
        assertTrue(body.contains("margen de ${rules.controlThreshold} o menos"))
        assertTrue(body.contains("${rules.rejectionPauseHours} horas"))
        assertEquals("el DAFO dice dos avisos al día", 2, rules.maxDailyNotifications)
    }
}
