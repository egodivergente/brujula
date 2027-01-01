package es.brujula.jitai.core.jitai.schedule

import es.brujula.jitai.core.jitai.JitaiEngine
import es.brujula.jitai.core.model.DayPlanItem
import es.brujula.jitai.core.model.DayTimeBlock
import es.brujula.jitai.core.model.JitaiActionKind
import es.brujula.jitai.core.model.JitaiExperimentalSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class WindowDeferralTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val minute = 60_000L

    private fun at(day: Int, hour: Int, min: Int = 0): Long =
        LocalDateTime.of(2026, 5, day, hour, min).atZone(madrid).toInstant().toEpochMilli()

    private val start = at(12, 21, 30)
    private val item = DayPlanItem(
        id = 7,
        title = "Noche",
        timeBlock = DayTimeBlock.NIGHT,
        timeLabel = "21:30",
        isVulnerableWindow = true,
        chosenAlternative = "Plan B",
        completed = false
    )
    private val colliding = JitaiExperimentalSettings(reevalDueAtMillis = start)

    private fun decide(
        now: Long,
        settings: JitaiExperimentalSettings = colliding,
        deferral: DeferredWindow? = null,
        plan: DayPlanItem? = item,
        prompted: Boolean = false
    ) = WindowDeferral.decide(plan, settings, deferral, prompted, now, madrid)

    private fun deferred(): DeferredWindow = (decide(start) as WindowStartAction.Defer).deferral

    @Test
    fun `si coincide con la reevaluacion se aplaza en vez de perderse`() {
        assertEquals(DeferredWindow(7, "7@21:30", start, start + 10 * minute), deferred())
        // La reevaluación puede vencer un poco después: se espera desde ella.
        val later = decide(start, colliding.copy(reevalDueAtMillis = start + 2 * minute))
        assertEquals(start + 12 * minute, (later as WindowStartAction.Defer).deferral.retryAtMillis)
    }

    @Test
    fun `sin coincidencia sigue el camino de siempre`() {
        assertEquals(WindowStartAction.Offer, decide(start, JitaiExperimentalSettings()))
        assertEquals(
            WindowStartAction.Offer,
            decide(start, colliding.copy(reevalDueAtMillis = start + 3 * minute))
        )
    }

    @Test
    fun `el aplazado sale despues y ya no choca con la reevaluacion`() {
        val pending = deferred()

        assertEquals(WindowStartAction.Wait, decide(start + minute, deferral = pending))
        assertEquals(WindowStartAction.Offer, decide(pending.retryAtMillis, deferral = pending))
        val outcome = JitaiEngine.evaluateVulnerableWindowStart(
            item, colliding.copy(notificationsSentToday = 1), pending.retryAtMillis, madrid
        )
        assertTrue(outcome.shouldSendNotification)
    }

    @Test
    fun `al llegar su hora sigue sujeto a pausa, tope y silencio`() {
        val retryAt = deferred().retryAtMillis
        listOf(
            colliding.copy(pausedUntilMillis = retryAt + minute),
            colliding.copy(notificationsSentToday = 2),
            colliding.copy(notificationsSentToday = 1, maxDailyNotifications = 1),
            colliding.copy(quietHoursStartHour = 21),
            colliding.copy(notificationsEnabled = false)
        ).forEach {
            assertFalse(JitaiEngine.evaluateVulnerableWindowStart(item, it, retryAt, madrid).shouldSendNotification)
        }
    }

    @Test
    fun `solo se aplaza una vez`() {
        val pending = deferred()
        val anotherCollision = colliding.copy(reevalDueAtMillis = pending.retryAtMillis)

        assertEquals(WindowStartAction.Offer, decide(pending.retryAtMillis, anotherCollision, pending))
        assertFalse(
            JitaiEngine.evaluateVulnerableWindowStart(item, anotherCollision, pending.retryAtMillis, madrid)
                .shouldSendNotification
        )
    }

    @Test
    fun `no se aplaza hacia el silencio ni hacia manana`() {
        val beforeQuiet = at(12, 22, 55)
        val lateItem = item.copy(timeLabel = "22:55")
        assertEquals(
            WindowStartAction.Offer,
            decide(beforeQuiet, colliding.copy(reevalDueAtMillis = beforeQuiet), plan = lateItem)
        )

        val beforeMidnight = at(12, 23, 55)
        val noQuiet = colliding.copy(
            reevalDueAtMillis = beforeMidnight, quietHoursStartHour = 8, quietHoursEndHour = 8
        )
        assertEquals(
            WindowStartAction.Offer,
            decide(beforeMidnight, noQuiet, plan = item.copy(timeLabel = "23:55"))
        )
    }

    @Test
    fun `si el aviso ya estaba bloqueado no hay nada que aplazar`() {
        assertEquals(WindowStartAction.Offer, decide(start, colliding.copy(notificationsSentToday = 2)))
        assertEquals(WindowStartAction.Offer, decide(start, colliding.copy(pausedUntilMillis = start + minute)))
    }

    @Test
    fun `deja de tener sentido si se completa, se borra, se avisa o pasa el momento`() {
        val pending = deferred()
        val retryAt = pending.retryAtMillis

        assertEquals(WindowStartAction.Skip, decide(retryAt, deferral = pending, plan = item.copy(completed = true)))
        assertEquals(WindowStartAction.Skip, decide(retryAt, deferral = pending, plan = item.copy(isVulnerableWindow = false)))
        assertEquals(WindowStartAction.Skip, decide(retryAt, deferral = pending, plan = null))
        assertEquals(WindowStartAction.Skip, decide(retryAt, deferral = pending, prompted = true))
        assertEquals(WindowStartAction.Offer, decide(start + 30 * minute, deferral = pending))
        assertEquals(WindowStartAction.Skip, decide(start + 31 * minute, deferral = pending))
    }

    @Test
    fun `un aplazamiento viejo no estorba al dia siguiente ni a otra hora`() {
        val pending = deferred()
        val quietReeval = JitaiExperimentalSettings()

        assertEquals(WindowStartAction.Offer, decide(at(13, 21, 30), quietReeval, pending))
        assertEquals(
            WindowStartAction.Offer,
            decide(start + 5 * minute, quietReeval, pending, plan = item.copy(timeLabel = "21:35"))
        )
    }

    @Test
    fun `la alarma aplazada sustituye a la normal sin duplicarla`() {
        val pending = deferred()
        val settings = JitaiExperimentalSettings()
        fun plan(now: Long, anchor: DayPlanItem = item) = JitaiSchedulePlanner.planTriggers(
            now, settings, listOf(anchor), madrid, listOf(pending)
        ).single()

        val waiting = plan(start + minute)
        assertEquals(pending.retryAtMillis, waiting.atMillis)
        assertEquals(JitaiSchedulePlanner.requestCodeForPlanItem(7), waiting.requestCode)
        // Teléfono apagado a su hora: suena al volver si aún está a tiempo; si no, mañana.
        assertEquals(start + 20 * minute + 1, plan(start + 20 * minute).atMillis)
        assertEquals(at(13, 21, 30), plan(start + 31 * minute).atMillis)
        assertEquals(at(13, 21, 30), plan(start + minute, item.copy(completed = true)).atMillis)
        assertEquals(at(12, 22, 0), plan(start + minute, item.copy(timeLabel = "22:00")).atMillis)
    }

    @Test
    fun `se guarda y se lee igual`() {
        val pending = deferred()

        assertEquals(pending, DeferredWindow.decode(pending.encode()))
        listOf("", "7|7@21:30|x|1", "7@21:30|1|2").forEach { assertNull(DeferredWindow.decode(it)) }
    }

    @Test
    fun `por que lo cuenta sin pedir nada`() {
        val record = JitaiEngine.deferredWindowRecord(item, colliding, start)

        assertEquals(JitaiActionKind.SUPPRESSED_BY_RULE, record.actionKind)
        assertFalse(record.wasNotified)
        assertFalse(JitaiEngine.isSuggestionStillRelevant(record, start))
        assertNotNull(record.ruleTrace)
    }
}
