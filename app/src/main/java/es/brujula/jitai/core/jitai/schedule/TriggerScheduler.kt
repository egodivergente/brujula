package es.brujula.jitai.core.jitai.schedule

/**
 * Quien de verdad pone y quita las alarmas. Es una interfaz para que el repositorio no
 * dependa de Android y se pueda probar con un doble.
 */
interface TriggerScheduler {

    /**
     * Deja programados exactamente [triggers]. Las alarmas de [knownPlanItemIds] (y la de la
     * reevaluación) que ya no tengan disparo se cancelan.
     */
    fun sync(triggers: List<ScheduledTrigger>, knownPlanItemIds: Collection<Long>)
}
