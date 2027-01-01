package es.brujula.jitai.core.jitai.schedule

/**
 * Memoria mínima de los disparos ya atendidos, para que ninguno avise dos veces: ni la misma
 * franja el mismo día (por ejemplo, si se atrasa el reloj y su alarma vuelve a sonar) ni la
 * misma reevaluación. Es lógica pura; quien la guarda es `PreferencesRepository`.
 */
data class PromptLedgerState(
    val epochDay: Long = 0L,
    val windowKeys: Set<String> = emptySet(),
    val announcedReevalDueAtMillis: Long = 0L
)

data class PromptClaim(val state: PromptLedgerState, val granted: Boolean)

object PromptLedger {

    /** Una franja se identifica por ancla y hora: si la persona cambia la hora, es otro aviso. */
    fun windowKey(planItemId: Long, timeLabel: String): String {
        val time = PlanTime.parse(timeLabel)?.let(PlanTime::format) ?: timeLabel.trim()
        return "$planItemId@$time"
    }

    /** Concede el aviso de una franja solo la primera vez que se pide en el día. */
    fun claimWindow(
        state: PromptLedgerState,
        planItemId: Long,
        timeLabel: String,
        todayEpochDay: Long
    ): PromptClaim {
        val today = if (state.epochDay == todayEpochDay) {
            state
        } else {
            state.copy(epochDay = todayEpochDay, windowKeys = emptySet())
        }
        val key = windowKey(planItemId, timeLabel)
        if (key in today.windowKeys) return PromptClaim(today, granted = false)
        return PromptClaim(today.copy(windowKeys = today.windowKeys + key), granted = true)
    }

    fun isWindowClaimed(
        state: PromptLedgerState,
        planItemId: Long,
        timeLabel: String,
        todayEpochDay: Long
    ): Boolean = state.epochDay == todayEpochDay && windowKey(planItemId, timeLabel) in state.windowKeys

    /** Cada reevaluación (identificada por su hora de vencimiento) se anuncia una sola vez. */
    fun claimReevaluation(state: PromptLedgerState, dueAtMillis: Long): PromptClaim {
        if (dueAtMillis <= 0L || state.announcedReevalDueAtMillis == dueAtMillis) {
            return PromptClaim(state, granted = false)
        }
        return PromptClaim(state.copy(announcedReevalDueAtMillis = dueAtMillis), granted = true)
    }
}
