package es.brujula.jitai.core.privacy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AppLockSessionTest {

    private val session = AppLockSession()

    private fun asksToUnlock() = session.needsUnlock(lockEnabled = true) { true }

    @Test
    fun `apagado no pide nada ni mira el telefono`() {
        assertFalse(
            session.needsUnlock(lockEnabled = false) {
                fail("no hacía falta mirar si el teléfono tiene bloqueo")
                true
            }
        )
    }

    @Test
    fun `al arrancar se pide y despues no`() {
        assertTrue(asksToUnlock())
        session.markUnlocked()
        assertFalse(asksToUnlock())
    }

    @Test
    fun `si el telefono no tiene bloqueo no deja a nadie fuera`() {
        assertFalse(session.needsUnlock(lockEnabled = true) { false })
    }

    @Test
    fun `una salida corta no vuelve a pedirlo`() {
        session.markUnlocked()
        session.onLeave(1_000)
        session.onReturn(1_000 + AppLockSession.GRACE_MILLIS - 1)
        assertFalse(asksToUnlock())
    }

    @Test
    fun `pasado el margen se vuelve a pedir`() {
        session.markUnlocked()
        session.onLeave(1_000)
        session.onReturn(1_000 + AppLockSession.GRACE_MILLIS)
        assertTrue(asksToUnlock())
    }

    @Test
    fun `volver sin haber salido no cierra nada`() {
        session.markUnlocked()
        session.onReturn(Long.MAX_VALUE)
        assertFalse(asksToUnlock())
    }

    @Test
    fun `cuenta desde la primera salida`() {
        session.markUnlocked()
        session.onLeave(0)
        session.onLeave(AppLockSession.GRACE_MILLIS)
        session.onReturn(AppLockSession.GRACE_MILLIS + 1)
        assertTrue(asksToUnlock())
    }

    @Test
    fun `irse sin desbloquear no abre la app`() {
        session.onLeave(0)
        session.onReturn(1)
        assertTrue(asksToUnlock())
    }
}
