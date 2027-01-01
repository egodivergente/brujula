package es.brujula.jitai.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgreedSummaryExportTest {

    private val reflection = MilestoneReflection(
        id = 42,
        checkpointWeek = 6,
        timestampMillis = 1_797_000_000_000,
        daysUsedLastMonth = 3,
        lossOfControlEpisodes = 1,
        wellbeingScore = 7,
        goalAttainmentScore = 6,
        reflectionNote = "Quedé en casa de un amigo y acabó mal"
    )

    @Test
    fun `el hito exportado conserva las cifras`() {
        val exported = reflection.toExport()

        assertEquals(6, exported.checkpointWeek)
        assertEquals(3, exported.daysUsedLastMonth)
        assertEquals(1, exported.lossOfControlEpisodes)
        assertEquals(7, exported.wellbeingScore)
        assertEquals(6, exported.goalAttainmentScore)
    }

    @Test
    fun `la nota personal no sale en el resumen`() {
        val summary = AgreedClinicalSummaryExport(
            generatedAtIso = "2026-12-25T00:00:00Z",
            privacyNotice = "aviso",
            programWeek = 6,
            goal = "Reducir daños",
            totalCheckInsCompleted = 12,
            last7DaysAdherencePercent = 57,
            averageMood = 6.1f,
            averageCraving = 4.2f,
            averagePerceivedControl = 6.5f,
            copingSessionsCompleted = 3,
            configuredZonesCount = 2,
            ruleVersion = 1,
            thresholdsSummary = "Impulso ≥7/10",
            milestoneReflections = listOf(reflection.toExport())
        )

        val json = Json.encodeToString(summary)

        assertTrue(json.contains("\"checkpointWeek\":6"))
        assertFalse(json.contains("reflectionNote"))
        assertFalse(json.contains("acabó mal"))
        assertFalse(json.contains("timestampMillis"))
    }
}
