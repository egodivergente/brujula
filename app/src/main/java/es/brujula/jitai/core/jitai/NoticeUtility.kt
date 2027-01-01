package es.brujula.jitai.core.jitai

import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.NoticeRating

/** Recuento de lo que pareció cada aviso que llegó a sonar. */
data class NoticeUtilitySummary(
    val sent: Int,
    val useful: Int,
    val untimely: Int,
    val repeated: Int
) {
    val rated: Int get() = useful + untimely + repeated
    val isEmpty: Boolean get() = sent == 0

    companion object {
        val EMPTY = NoticeUtilitySummary(0, 0, 0, 0)
    }
}

object NoticeUtility {

    /** Antes de media hora la persona aún puede estar con lo que el aviso le propuso. */
    private const val ASK_AFTER_MILLIS = 30L * 60_000L

    /** Pasado un día ya no se recuerda bien; preguntar entonces daría un dato inventado. */
    private const val ASK_UNTIL_MILLIS = 24L * 60L * 60_000L

    fun summarize(decisions: List<JitaiDecisionRecord>): NoticeUtilitySummary {
        val notices = decisions.filter { it.wasNotified }
        return NoticeUtilitySummary(
            sent = notices.size,
            useful = notices.count { it.noticeRating == NoticeRating.USEFUL },
            untimely = notices.count { it.noticeRating == NoticeRating.UNTIMELY },
            repeated = notices.count { it.noticeRating == NoticeRating.REPEATED }
        )
    }

    /**
     * El aviso por el que se puede preguntar en Inicio: solo el último, si no está valorado y
     * es reciente. Uno anterior sin valorar se queda así; no se persigue a nadie.
     */
    fun noticeToRate(decisions: List<JitaiDecisionRecord>, nowMillis: Long): JitaiDecisionRecord? {
        val last = decisions.filter { it.wasNotified }.maxByOrNull { it.timestampMillis } ?: return null
        val age = nowMillis - last.timestampMillis
        return last.takeIf { it.noticeRating == null && age in ASK_AFTER_MILLIS..ASK_UNTIL_MILLIS }
    }
}
