package es.brujula.jitai.core.data

import es.brujula.jitai.core.database.DemoSeedBuilder
import es.brujula.jitai.core.jitai.NoticeUtilitySummary
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** El resumen para enfermería, en sus tres formas: texto, JSON propio y FHIR. */
class AgreedSummaryTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val now = LocalDateTime.parse("2026-12-25T10:00:00").atZone(madrid).toInstant().toEpochMilli()
    private val seed = DemoSeedBuilder.build(now, madrid)
    private val generatedAt = "2026-12-25T09:00:00Z"

    private val summary = AgreedSummary.build(
        settings = JitaiExperimentalSettings(),
        checkIns = seed.checkIns.map { it.toDomain() },
        zonesCount = seed.zones.size,
        copingSessions = seed.copingSessions.map { it.toDomain() },
        milestones = seed.milestones.map { it.toDomain() },
        adherenceLast7DaysPercent = 86,
        generatedAtIso = generatedAt
    )

    /** El mismo, con lo que se añade cuando ya hay días y avisos que contar. */
    private val full = AgreedSummary.build(
        settings = JitaiExperimentalSettings(),
        checkIns = seed.checkIns.map { it.toDomain() },
        zonesCount = seed.zones.size,
        copingSessions = seed.copingSessions.map { it.toDomain() },
        milestones = seed.milestones.map { it.toDomain() },
        adherenceLast7DaysPercent = 86,
        generatedAtIso = generatedAt,
        adherenceSinceStart = Adherence.SinceStart(daysWithCheckIn = 19, daysElapsed = 22),
        noticeUtility = NoticeUtilitySummary(sent = 6, useful = 3, untimely = 1, repeated = 1)
    )

    private val empty = AgreedSummary.build(
        settings = JitaiExperimentalSettings(),
        checkIns = emptyList(),
        zonesCount = 0,
        copingSessions = emptyList(),
        milestones = emptyList(),
        adherenceLast7DaysPercent = 0,
        generatedAtIso = generatedAt
    )

    @Test
    fun `el texto se lee sin abrir nada`() {
        val text = AgreedSummary.toPlainText(summary)

        assertTrue(text.startsWith("BRÚJULA · Resumen para enfermería"))
        assertTrue(text.contains("Generado: 2026-12-25"))
        assertTrue(text.contains("Registros: 27"))
        assertTrue(text.contains("El impulso bajó en 6 de 7"))
        assertTrue(text.contains("- Dejar pasar la ola (2): impulso \u22123,5"))
        assertTrue(text.endsWith(AgreedSummary.PRIVACY_NOTICE))
    }

    @Test
    fun `nada de lo que se comparte lleva notas ni lugares ni coordenadas`() {
        val shared = listOf(
            AgreedSummary.toPlainText(summary),
            AgreedSummary.toJson(summary),
            FhirSummaryExport.toBundleJson(summary),
            AgreedSummary.toPlainText(full),
            FhirSummaryExport.toBundleJson(full)
        )
        val kept = seed.checkIns.map { it.personalNote } +
            seed.zones.map { it.name } +
            seed.zones.map { it.anchorReminder } +
            seed.zones.flatMap { listOfNotNull(it.latitude, it.longitude) }.map { it.toString() } +
            seed.milestones.map { it.reflectionNote } +
            seed.plan.map { it.title } +
            seed.plan.map { it.chosenAlternative }

        assertTrue(kept.count { it.isNotBlank() } > 20)
        shared.forEach { text ->
            kept.filter { it.isNotBlank() }.forEach { secret ->
                assertFalse("se ha colado «$secret»", text.contains(secret))
            }
        }
    }

    @Test
    fun `dice los dias con registro y para que sirvieron los avisos`() {
        val text = AgreedSummary.toPlainText(full)

        assertTrue(text.contains("Días con registro desde el primero (22 días): 86 %"))
        assertTrue(text.contains("objetivo exploratorio ≥70 %"))
        assertTrue(
            text.contains("Avisos recibidos: 6 · valorados 5 (útiles 3, en mal momento 1, repetidos 1)")
        )
    }

    @Test
    fun `sin avisos ni registros no aparecen esas lineas`() {
        val text = AgreedSummary.toPlainText(empty)

        assertFalse(text.contains("desde el primero"))
        assertFalse(text.contains("Avisos recibidos"))
    }

    @Test
    fun `el fhir completo suma adherencia y avisos sin repetir codigo`() {
        val codes = FhirSummaryExport.toBundle(full).getValue("entry").jsonArray.map {
            it.jsonObject.getValue("resource").jsonObject.getValue("code").jsonObject
                .getValue("coding").jsonArray.single().jsonObject.getValue("code").jsonPrimitive.content
        }

        assertEquals(18, codes.size)
        assertEquals(18, codes.toSet().size)
        assertTrue(codes.containsAll(listOf("dias-con-registro-desde-inicio", "avisos-inoportunos")))
    }

    @Test
    fun `los cambios llevan su signo y coma decimal`() {
        assertEquals("\u22122,3", AgreedSummary.signed(-2.3f))
        assertEquals("+1,9", AgreedSummary.signed(1.9f))
        assertEquals("0,0", AgreedSummary.signed(0f))
        assertEquals("6,1", AgreedSummary.one(6.1f))
    }

    @Test
    fun `sin reevaluaciones no inventa un resultado`() {
        assertNull(empty.proximalOutcome)
        assertEquals(0f, empty.averageCraving, 0f)
        assertFalse(AgreedSummary.toPlainText(empty).contains("Tras un momento intenso"))
    }

    @Test
    fun `el fhir es un bundle de observaciones finales`() {
        val bundle = FhirSummaryExport.toBundle(summary)
        val resources = bundle.getValue("entry").jsonArray.map { it.jsonObject.getValue("resource").jsonObject }

        assertEquals("Bundle", bundle.getValue("resourceType").jsonPrimitive.content)
        assertEquals("collection", bundle.getValue("type").jsonPrimitive.content)
        assertEquals(generatedAt, bundle.getValue("timestamp").jsonPrimitive.content)
        assertEquals(13, resources.size)
        resources.forEach { resource ->
            assertEquals("Observation", resource.getValue("resourceType").jsonPrimitive.content)
            assertEquals("final", resource.getValue("status").jsonPrimitive.content)
            assertEquals(generatedAt, resource.getValue("effectiveDateTime").jsonPrimitive.content)
        }
    }

    @Test
    fun `cada observacion lleva un codigo propio y un solo valor`() {
        val resources = FhirSummaryExport.toBundle(summary).getValue("entry").jsonArray
            .map { it.jsonObject.getValue("resource").jsonObject }
        val codings = resources.map {
            it.getValue("code").jsonObject.getValue("coding").jsonArray.single().jsonObject
        }

        codings.forEach {
            assertEquals(FhirSummaryExport.CODE_SYSTEM, it.getValue("system").jsonPrimitive.content)
        }
        assertEquals(resources.size, codings.map { it.getValue("code").jsonPrimitive.content }.toSet().size)
        resources.forEach { resource ->
            assertEquals(1, resource.keys.count { it.startsWith("value") })
        }
    }

    @Test
    fun `el fhir no identifica a nadie`() {
        FhirSummaryExport.toBundle(summary).getValue("entry").jsonArray
            .map { it.jsonObject.getValue("resource").jsonObject }
            .forEach { resource ->
                assertFalse(resource.containsKey("subject"))
                assertFalse(resource.containsKey("performer"))
                assertFalse(resource.containsKey("note"))
            }
    }

    @Test
    fun `los identificadores del bundle son estables y distintos`() {
        fun ids() = FhirSummaryExport.toBundle(summary).getValue("entry").jsonArray
            .map { it.jsonObject.getValue("fullUrl").jsonPrimitive.content }

        assertEquals(ids(), ids())
        assertEquals(ids().size, ids().toSet().size)
        ids().forEach { assertTrue(it.startsWith("urn:uuid:")) }
    }

    @Test
    fun `sin reevaluaciones el fhir trae las cifras basicas, la semana y la meta`() {
        assertEquals(8, FhirSummaryExport.toBundle(empty).getValue("entry").jsonArray.size)
    }

    @Test
    fun `el json del fhir se puede volver a leer`() {
        val parsed = Json.parseToJsonElement(FhirSummaryExport.toBundleJson(summary)).jsonObject

        assertEquals("Bundle", parsed.getValue("resourceType").jsonPrimitive.content)
        assertEquals(13, parsed.getValue("entry").jsonArray.size)
    }
}
