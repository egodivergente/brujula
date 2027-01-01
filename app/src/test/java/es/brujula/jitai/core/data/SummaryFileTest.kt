package es.brujula.jitai.core.data

import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SummaryFileTest {

    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun `el archivo lleva la fecha en el nombre y el resumen tal cual`() {
        val folder = File(temporary.root, "resumen")
        val file = SummaryFile.write(folder, "{\"nota\":\"Ánimo\"}", LocalDate.of(2026, 12, 31))

        assertEquals("resumen-brujula-2026-12-31.json", file.name)
        assertEquals("{\"nota\":\"Ánimo\"}", file.readText(Charsets.UTF_8))
    }

    @Test
    fun `solo se guarda el último resumen`() {
        val folder = File(temporary.root, "resumen")
        SummaryFile.write(folder, "{}", LocalDate.of(2026, 12, 17))
        SummaryFile.write(folder, "{}", LocalDate.of(2026, 12, 31))

        assertEquals(listOf("resumen-brujula-2026-12-31.json"), folder.list()?.toList())
    }
}
