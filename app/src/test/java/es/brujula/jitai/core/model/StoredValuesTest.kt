package es.brujula.jitai.core.model

import es.brujula.jitai.core.database.EmaCheckInEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoredValuesTest {

    @Test
    fun `sin meta guardada la inicial es no consumir`() {
        assertEquals(ProgramGoalType.ABSTINENCE, ProgramGoalType.fromStored(null))
        assertEquals(ProgramGoalType.ABSTINENCE, ProgramGoalType.fromStored("VALOR_DESCONOCIDO"))
        assertEquals(ProgramGoalType.ABSTINENCE, JitaiExperimentalSettings().programGoal)
    }

    @Test
    fun `la meta que ya se eligio se respeta`() {
        ProgramGoalType.entries.forEach { assertEquals(it, ProgramGoalType.fromStored(it.name)) }
    }

    @Test
    fun `los registros antiguos con etiqueta se siguen leyendo`() {
        listOf("STIMULANTS", "COMBINED", "OTHER", "NONE").forEach { stored ->
            val old = EmaCheckInEntity(
                timestampMillis = 1L,
                mood = 5,
                craving = 4,
                sexualDesire = 3,
                perceivedControl = 6,
                availableForSupport = true,
                isDriving = false,
                substanceTag = stored,
                personalNote = "",
                isReevaluation = false
            ).toDomain()
            assertEquals(stored, SubstanceContextTag.valueOf(old.substanceTag).name)
        }
    }

    @Test
    fun `un recuento alto de episodios se conserva entero`() {
        assertTrue(MilestoneCounts.areValid(days = 30, episodes = 45))
    }

    @Test
    fun `lo que no es un recuento valido no se ajusta, se rechaza`() {
        assertFalse(MilestoneCounts.areValid(days = 31, episodes = 0))
        assertFalse(MilestoneCounts.areValid(days = -1, episodes = 0))
        assertFalse(MilestoneCounts.areValid(days = 3, episodes = -1))
    }

    @Test
    fun `cero es una respuesta`() {
        assertTrue(MilestoneCounts.areValid(days = 0, episodes = 0))
    }

    @Test
    fun `la valoracion de un aviso se lee como se guardo`() {
        NoticeRating.entries.forEach { assertEquals(it, NoticeRating.fromStored(it.name)) }
        assertNull(NoticeRating.fromStored(null))
        assertNull(NoticeRating.fromStored("VALOR_DESCONOCIDO"))
    }
}
