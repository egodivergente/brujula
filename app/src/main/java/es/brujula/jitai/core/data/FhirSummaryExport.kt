package es.brujula.jitai.core.data

import es.brujula.jitai.core.model.AgreedClinicalSummaryExport
import es.brujula.jitai.core.model.SinceLastSummaryExport
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.util.UUID

/**
 * El mismo resumen pactado, como `Bundle` de FHIR R4 con una `Observation` por cifra, para
 * que una historia clínica pueda leerlo sin teclearlo.
 *
 * Es una demostración de interoperabilidad, no una integración: los códigos son propios
 * (no hay un LOINC ni un SNOMED CT validado para estas escalas de 0 a 10), el sistema de
 * códigos es un identificador de ejemplo y el recurso no lleva paciente, porque la app no
 * sabe quién es la persona.
 */
object FhirSummaryExport {

    /** Identificador de ejemplo: no está publicado en ningún servidor de terminología. */
    const val CODE_SYSTEM = "http://example.org/fhir/brujula/CodeSystem/resumen-pactado"
    private const val UCUM = "http://unitsofmeasure.org"
    private const val CATEGORY_SYSTEM = "http://terminology.hl7.org/CodeSystem/observation-category"

    private val prettyJson = Json { prettyPrint = true }

    fun toBundleJson(summary: AgreedClinicalSummaryExport): String =
        prettyJson.encodeToString(JsonObject.serializer(), toBundle(summary))

    fun toBundle(summary: AgreedClinicalSummaryExport): JsonObject {
        val observations = buildList {
            add(score(summary, "animo-medio", "Ánimo medio autoinformado (0-10)", summary.averageMood))
            add(score(summary, "impulso-medio", "Impulso de consumo medio autoinformado (0-10)", summary.averageCraving))
            add(score(summary, "margen-medio", "Margen percibido medio autoinformado (0-10)", summary.averagePerceivedControl))
            add(
                observation(summary, "dias-con-registro-7d", "Días con registro en los últimos 7 días") {
                    putJsonObject("valueQuantity") {
                        put("value", summary.last7DaysAdherencePercent)
                        put("unit", "%")
                        put("system", UCUM)
                        put("code", "%")
                    }
                }
            )
            summary.adherenceSinceStartPercent?.let { percent ->
                add(
                    observation(summary, "dias-con-registro-desde-inicio", "Días con registro desde el primero") {
                        putJsonObject("valueQuantity") {
                            put("value", percent)
                            put("unit", "%")
                            put("system", UCUM)
                            put("code", "%")
                        }
                    }
                )
            }
            add(count(summary, "registros-totales", "Registros completados", summary.totalCheckInsCompleted))
            add(count(summary, "pausas-de-calma", "Pausas de calma completadas", summary.copingSessionsCompleted))
            summary.proximalOutcome?.let { outcome ->
                add(count(summary, "reevaluaciones", "Reevaluaciones tras un momento intenso", outcome.reevaluationsCompleted))
                add(count(summary, "reevaluaciones-con-menos-impulso", "Reevaluaciones en las que el impulso bajó", outcome.timesCravingEased))
                add(score(summary, "cambio-impulso-tras-momento-intenso", "Cambio medio del impulso tras un momento intenso (puntos)", outcome.meanCravingChange))
                add(score(summary, "cambio-margen-tras-momento-intenso", "Cambio medio del margen tras un momento intenso (puntos)", outcome.meanPerceivedControlChange))
            }
            summary.noticeUtility?.let { notices ->
                add(count(summary, "avisos-recibidos", "Avisos recibidos", notices.noticesSent))
                add(count(summary, "avisos-utiles", "Avisos valorados como útiles", notices.useful))
                add(count(summary, "avisos-inoportunos", "Avisos valorados como en mal momento", notices.untimely))
                add(count(summary, "avisos-repetidos", "Avisos valorados como repetidos", notices.repeated))
            }
            add(count(summary, "semana-programa", "Semana del programa (de 12)", summary.programWeek))
            add(observation(summary, "meta", "Meta elegida") { put("valueString", summary.goal) })
            summary.firstCheckInIso?.let { first ->
                add(observation(summary, "primer-registro", "Fecha del primer registro") { put("valueDateTime", first) })
            }
            summary.sinceLastSummary?.let { addAll(period(summary, it)) }
        }

        return buildJsonObject {
            put("resourceType", "Bundle")
            put("type", "collection")
            put("timestamp", summary.generatedAtIso)
            putJsonArray("entry") {
                observations.forEach { resource ->
                    add(
                        buildJsonObject {
                            put("fullUrl", "urn:uuid:" + stableId(summary, resource))
                            put("resource", resource)
                        }
                    )
                }
            }
        }
    }

    /**
     * Las mismas cifras contadas solo desde el resumen anterior: mismo código y, en lugar de
     * un instante, el periodo que cubren (`effectivePeriod`).
     */
    private fun period(summary: AgreedClinicalSummaryExport, since: SinceLastSummaryExport): List<JsonObject> {
        val from = since.fromIso
        return buildList {
            add(count(summary, "registros-totales", "Registros completados", since.checkIns, from))
            since.averageMood?.let { add(score(summary, "animo-medio", "Ánimo medio autoinformado (0-10)", it, from)) }
            since.averageCraving?.let {
                add(score(summary, "impulso-medio", "Impulso de consumo medio autoinformado (0-10)", it, from))
            }
            since.averagePerceivedControl?.let {
                add(score(summary, "margen-medio", "Margen percibido medio autoinformado (0-10)", it, from))
            }
            add(
                observation(summary, "dias-con-registro", "Días con registro en el periodo", from) {
                    putJsonObject("valueQuantity") {
                        put("value", since.daysWithCheckInPercent)
                        put("unit", "%")
                        put("system", UCUM)
                        put("code", "%")
                    }
                }
            )
            add(count(summary, "pausas-de-calma", "Pausas de calma completadas", since.copingSessions, from))
            since.proximalOutcome?.let {
                add(count(summary, "reevaluaciones", "Reevaluaciones tras un momento intenso", it.reevaluationsCompleted, from))
                add(count(summary, "reevaluaciones-con-menos-impulso", "Reevaluaciones en las que el impulso bajó", it.timesCravingEased, from))
                add(score(summary, "cambio-impulso-tras-momento-intenso", "Cambio medio del impulso tras un momento intenso (puntos)", it.meanCravingChange, from))
                add(score(summary, "cambio-margen-tras-momento-intenso", "Cambio medio del margen tras un momento intenso (puntos)", it.meanPerceivedControlChange, from))
            }
            since.noticeUtility?.let {
                add(count(summary, "avisos-recibidos", "Avisos recibidos", it.noticesSent, from))
                add(count(summary, "avisos-utiles", "Avisos valorados como útiles", it.useful, from))
                add(count(summary, "avisos-inoportunos", "Avisos valorados como en mal momento", it.untimely, from))
                add(count(summary, "avisos-repetidos", "Avisos valorados como repetidos", it.repeated, from))
            }
        }
    }

    private fun score(
        summary: AgreedClinicalSummaryExport,
        code: String,
        display: String,
        value: Float,
        periodStart: String? = null
    ) = observation(summary, code, display, periodStart) {
        putJsonObject("valueQuantity") {
            put("value", value)
            put("unit", "puntos")
            put("system", UCUM)
            put("code", "{score}")
        }
    }

    private fun count(
        summary: AgreedClinicalSummaryExport,
        code: String,
        display: String,
        value: Int,
        periodStart: String? = null
    ) = observation(summary, code, display, periodStart) { put("valueInteger", value) }

    private fun observation(
        summary: AgreedClinicalSummaryExport,
        code: String,
        display: String,
        periodStart: String? = null,
        value: JsonObjectBuilder.() -> Unit
    ): JsonObject = buildJsonObject {
        put("resourceType", "Observation")
        put("status", "final")
        put(
            "category",
            buildJsonArray {
                add(
                    buildJsonObject {
                        putJsonArray("coding") {
                            add(
                                buildJsonObject {
                                    put("system", CATEGORY_SYSTEM)
                                    put("code", "survey")
                                    put("display", "Survey")
                                }
                            )
                        }
                    }
                )
            }
        )
        putJsonObject("code") {
            putJsonArray("coding") {
                add(
                    buildJsonObject {
                        put("system", CODE_SYSTEM)
                        put("code", code)
                        put("display", display)
                    }
                )
            }
            put("text", display)
        }
        if (periodStart == null) {
            put("effectiveDateTime", summary.generatedAtIso)
        } else {
            putJsonObject("effectivePeriod") {
                put("start", periodStart)
                put("end", summary.generatedAtIso)
            }
        }
        value()
    }

    private fun stableId(summary: AgreedClinicalSummaryExport, resource: JsonObject): String {
        val code = resource["code"].toString() + (resource["effectivePeriod"]?.toString() ?: "")
        return UUID.nameUUIDFromBytes((summary.generatedAtIso + code).toByteArray(Charsets.UTF_8)).toString()
    }
}
