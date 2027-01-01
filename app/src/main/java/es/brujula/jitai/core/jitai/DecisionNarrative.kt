package es.brujula.jitai.core.jitai

import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord

enum class DecisionTone { CALM, GENTLE, ATTENTIVE, HUMAN, SILENT }

/**
 * Cómo se cuenta una decisión del motor en el diario «Por qué». Solo pone palabras a lo que
 * ya está guardado: no decide nada.
 */
object DecisionNarrative {

    fun whatItDid(kind: JitaiActionKind): String = when (kind) {
        JitaiActionKind.NONE -> "No hizo nada: no hacía falta"
        JitaiActionKind.CHOOSE_COPING_OR_HUMAN -> "Ofreció elegir: pausa guiada o enfermería"
        JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT -> "Puso por delante a una persona"
        JitaiActionKind.OFFER_PLANNED_ALTERNATIVE -> "Recordó una alternativa elegida de antemano"
        JitaiActionKind.INVITE_NEUTRAL_CHECKIN -> "Invitó a parar un segundo, sin suponer nada"
        JitaiActionKind.INVITE_CRAVING_REEVALUATION -> "Invitó a volver a sentir"
        JitaiActionKind.SUPPRESSED_BY_RULE -> "Se calló a propósito"
    }

    fun tone(kind: JitaiActionKind): DecisionTone = when (kind) {
        JitaiActionKind.NONE -> DecisionTone.CALM
        JitaiActionKind.OFFER_PLANNED_ALTERNATIVE,
        JitaiActionKind.INVITE_NEUTRAL_CHECKIN,
        JitaiActionKind.INVITE_CRAVING_REEVALUATION -> DecisionTone.GENTLE
        JitaiActionKind.CHOOSE_COPING_OR_HUMAN -> DecisionTone.ATTENTIVE
        JitaiActionKind.PRIORITIZE_HUMAN_SUPPORT -> DecisionTone.HUMAN
        JitaiActionKind.SUPPRESSED_BY_RULE -> DecisionTone.SILENT
    }

    /** Si la decisión pedía algo a la persona: qué contestó. Si no pedía nada, `null`. */
    fun answer(record: JitaiDecisionRecord): String? {
        if (record.actionKind == JitaiActionKind.NONE ||
            record.actionKind == JitaiActionKind.SUPPRESSED_BY_RULE
        ) {
            return null
        }
        return when (record.userResponse) {
            JitaiDecisionRecord.RESPONSE_ACCEPTED -> "Aceptada"
            JitaiDecisionRecord.RESPONSE_SNOOZED_4H -> "«Ahora no» · avisos en pausa 4 h"
            JitaiDecisionRecord.RESPONSE_DISMISSED -> "Descartada"
            JitaiDecisionRecord.RESPONSE_PENDING -> "Sin respuesta"
            else -> null
        }
    }

    fun channel(record: JitaiDecisionRecord): String =
        if (record.wasNotified) "Con aviso" else "Solo dentro de la app"

    /** La traza guarda varias frases separadas por « · »: una por línea se lee mejor. */
    fun traceLines(record: JitaiDecisionRecord): List<String> =
        record.ruleTrace.split(" · ").map { it.trim() }.filter { it.isNotEmpty() }
}
