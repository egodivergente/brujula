package es.brujula.jitai.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CuratedClinicalContentTest {
    @Test
    fun `ejercicios con identificadores únicos y contenido`() {
        val coping = CuratedClinicalContent.copingExercises
        val breathing = CuratedClinicalContent.breathingPatterns
        assertTrue(coping.isNotEmpty())
        assertTrue(breathing.isNotEmpty())
        val ids = coping.map { it.id } + breathing.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        coping.forEach { assertTrue(it.id, it.steps.isNotEmpty()) }
        breathing.forEach {
            assertTrue(it.id, it.inhaleSec > 0 && it.exhaleSec > 0 && it.recommendedCycles > 0)
        }
    }

    @Test
    fun `el apoyo conserva los ejercicios asociados a registros anteriores`() {
        val ids = CuratedClinicalContent.copingExercises.map { it.id }
        assertEquals(listOf("urge_surfing_3m", "grounding_54321", "safe_exit_plan", "gentle_landing"), ids)
    }
}
