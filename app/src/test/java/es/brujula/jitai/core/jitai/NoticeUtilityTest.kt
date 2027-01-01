package es.brujula.jitai.core.jitai

import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiDecisionRecord
import es.brujula.jitai.core.model.JitaiTriggerSource
import es.brujula.jitai.core.model.NoticeRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeUtilityTest {

    private val now = 1_800_000_000_000L
    private val minute = 60_000L
    private val hour = 60 * minute

    private fun decision(
        id: Long,
        ago: Long,
        notified: Boolean = true,
        rating: NoticeRating? = null
    ) = JitaiDecisionRecord(
        id = id,
        timestampMillis = now - ago,
        triggerSource = JitaiTriggerSource.entries.first(),
        actionKind = JitaiActionKind.entries.first(),
        headline = "",
        explanation = "",
        ruleTrace = "",
        wasNotified = notified,
        noticeRating = rating
    )

    @Test
    fun `solo cuentan los avisos que sonaron`() {
        val summary = NoticeUtility.summarize(
            listOf(
                decision(1, hour, rating = NoticeRating.USEFUL),
                decision(2, hour, rating = NoticeRating.UNTIMELY),
                decision(3, hour, rating = NoticeRating.REPEATED),
                decision(4, hour),
                decision(5, hour, notified = false, rating = NoticeRating.USEFUL)
            )
        )

        assertEquals(NoticeUtilitySummary(sent = 4, useful = 1, untimely = 1, repeated = 1), summary)
        assertEquals(3, summary.rated)
        assertTrue(NoticeUtility.summarize(emptyList()).isEmpty)
    }

    @Test
    fun `se pregunta entre media hora y un dia despues`() {
        fun asked(ago: Long) = NoticeUtility.noticeToRate(listOf(decision(1, ago)), now)?.id

        assertNull(asked(29 * minute))
        assertEquals(1L, asked(30 * minute))
        assertEquals(1L, asked(24 * hour))
        assertNull(asked(24 * hour + 1))
    }

    @Test
    fun `solo se pregunta por el ultimo aviso`() {
        val rated = decision(2, 2 * hour, rating = NoticeRating.USEFUL)
        val older = decision(1, 5 * hour)

        assertNull(NoticeUtility.noticeToRate(listOf(older, rated), now))
        assertNull(NoticeUtility.noticeToRate(listOf(older, decision(3, minute)), now))
        assertEquals(2L, NoticeUtility.noticeToRate(listOf(older, rated.copy(noticeRating = null)), now)?.id)
    }

    @Test
    fun `una decision sin aviso no se pregunta ni tapa al aviso anterior`() {
        val silent = decision(2, hour, notified = false)

        assertNull(NoticeUtility.noticeToRate(listOf(silent), now))
        assertEquals(1L, NoticeUtility.noticeToRate(listOf(silent, decision(1, 3 * hour)), now)?.id)
    }
}
