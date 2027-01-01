package es.brujula.jitai.core.data

import es.brujula.jitai.core.database.DemoSeedBuilder
import es.brujula.jitai.core.model.EmaCheckIn
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import es.brujula.jitai.core.model.SummaryAnchors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Lo que se cuenta desde el resumen anterior, y desde cuándo. */
class SinceLastSummaryTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(madrid).toInstant().toEpochMilli()

    private fun checkIn(at: String, craving: Int, again: Boolean = false) = EmaCheckIn(
        timestampMillis = at(at), mood = 6, craving = craving, sexualDesire = 0, perceivedControl = 4,
        availableForSupport = true, isDriving = false, isReevaluation = again
    )

    @Test
    fun `sin un resumen de otro dia no hay periodo`() {
        val now = at("2026-12-31T16:00:00")

        assertNull(SummaryAnchors().periodStart(now, madrid))
        assertNull(SummaryAnchors(at("2026-12-31T09:00:00")).periodStart(now, madrid))
    }

    @Test
    fun `compartir dos veces el mismo dia no acorta el periodo`() {
        val first = at("2026-12-17T10:00:00")
        val today = at("2026-12-31T10:00:00")
        val again = at("2026-12-31T10:05:00")

        val anchors = SummaryAnchors().shared(first, madrid).shared(today, madrid)
        assertEquals(first, anchors.periodStart(again, madrid))
        assertEquals(first, anchors.shared(again, madrid).periodStart(at("2026-12-31T18:00:00"), madrid))
        assertEquals(again, anchors.shared(again, madrid).periodStart(at("2027-01-14T10:00:00"), madrid))
    }

    @Test
    fun `solo cuenta lo posterior, y un momento intenso de antes puede revisarse despues`() {
        val from = at("2026-12-17T12:00:00")
        val records = listOf(
            checkIn("2026-12-16T10:00:00", craving = 2),
            checkIn("2026-12-17T11:30:00", craving = 8),
            checkIn("2026-12-17T12:10:00", craving = 3, again = true),
            checkIn("2026-12-19T10:00:00", craving = 6)
        )

        val since = SinceLastSummary.build(
            from, at("2026-12-21T09:00:00"), madrid, records, emptyList(), emptyList()
        )

        assertEquals(2, since.checkIns)
        assertEquals(4.5f, since.averageCraving!!, 0f)
        assertEquals(40, since.daysWithCheckInPercent)
        assertEquals(1, since.proximalOutcome!!.reevaluationsCompleted)
        assertEquals(1, since.proximalOutcome!!.timesCravingEased)
        assertNull(since.noticeUtility)
        assertEquals("2026-12-17T11:00:00Z", since.fromIso)
    }

    @Test
    fun `un registro del mismo dia del corte no sale como cero dias`() {
        val since = SinceLastSummary.build(
            at("2026-12-30T10:00:00"), at("2026-12-31T09:00:00"), madrid,
            listOf(checkIn("2026-12-30T18:00:00", craving = 4)), emptyList(), emptyList()
        )

        assertEquals(1, since.checkIns)
        assertEquals(50, since.daysWithCheckInPercent)
    }

    @Test
    fun `la fecha del primer registro viaja con el resumen`() {
        val records = listOf(checkIn("2026-12-19T10:00:00", craving = 6), checkIn("2026-12-17T12:00:00", craving = 2))
        val summary = AgreedSummary.build(
            settings = JitaiExperimentalSettings(),
            checkIns = records,
            zonesCount = 0,
            copingSessions = emptyList(),
            milestones = emptyList(),
            adherenceLast7DaysPercent = 0,
            generatedAtIso = "2026-12-20T09:00:00Z"
        )

        assertEquals("2026-12-17T11:00:00Z", summary.firstCheckInIso)
        val first = FhirSummaryExport.toBundle(summary).getValue("entry").jsonArray
            .map { it.jsonObject.getValue("resource").jsonObject }
            .single { "valueDateTime" in it }
        assertEquals("2026-12-17T11:00:00Z", first.getValue("valueDateTime").jsonPrimitive.content)
    }

    @Test
    fun `sin registros nuevos no inventa medias`() {
        val since = SinceLastSummary.build(
            at("2026-12-17T12:00:00"), at("2026-12-31T12:00:00"), madrid, emptyList(), emptyList(), emptyList()
        )

        assertEquals(0, since.checkIns)
        assertNull(since.averageMood)
        assertNull(since.proximalOutcome)
    }

    @Test
    fun `la demostracion enseña dos semanas aunque no se haya compartido`() {
        val now = at("2026-12-31T12:00:00")

        assertNull(SinceLastSummary.start(JitaiExperimentalSettings(), now, madrid))
        assertEquals(
            now - 14 * 86_400_000L,
            SinceLastSummary.start(JitaiExperimentalSettings(showcaseDataActive = true), now, madrid)
        )
    }

    @Test
    fun `el fhir lleva el periodo aparte, sin chocar con lo acumulado`() {
        val now = at("2026-12-25T10:00:00")
        val seed = DemoSeedBuilder.build(now, madrid)
        val checkIns = seed.checkIns.map { it.toDomain() }
        val since = SinceLastSummary.build(
            now - 7 * 86_400_000L, now, madrid, checkIns, seed.copingSessions.map { it.toDomain() }, emptyList()
        )
        val summary = AgreedSummary.build(
            settings = JitaiExperimentalSettings(),
            checkIns = checkIns,
            zonesCount = 0,
            copingSessions = emptyList(),
            milestones = emptyList(),
            adherenceLast7DaysPercent = 86,
            generatedAtIso = Instant.ofEpochMilli(now).toString(),
            sinceLastSummary = since
        )

        val entries = FhirSummaryExport.toBundle(summary).getValue("entry").jsonArray.map { it.jsonObject }
        val resources = entries.map { it.getValue("resource").jsonObject }
        val (period, total) = resources.partition { "effectivePeriod" in it }

        fun codeOf(resource: JsonObject) = resource.getValue("code").jsonObject
            .getValue("coding").jsonArray.single().jsonObject.getValue("code").jsonPrimitive.content

        assertTrue(period.isNotEmpty())
        assertTrue(total.all { "effectiveDateTime" in it })
        assertEquals(period.size, period.map(::codeOf).toSet().size)
        assertEquals(entries.size, entries.map { it.getValue("fullUrl").jsonPrimitive.content }.toSet().size)
        period.forEach {
            val range = it.getValue("effectivePeriod").jsonObject
            assertEquals(since.fromIso, range.getValue("start").jsonPrimitive.content)
            assertEquals(summary.generatedAtIso, range.getValue("end").jsonPrimitive.content)
        }
        val records = period.single { codeOf(it) == "registros-totales" }
        assertEquals(since.checkIns.toString(), records.getValue("valueInteger").jsonPrimitive.content)
        assertTrue(since.checkIns in 1 until checkIns.size)
        assertTrue(AgreedSummary.toPlainText(summary).contains("Desde el resumen anterior (2026-12-18):"))
    }
}
