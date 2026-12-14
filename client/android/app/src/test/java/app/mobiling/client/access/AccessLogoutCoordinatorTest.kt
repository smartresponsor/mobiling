package app.mobiling.client.access

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessLogoutCoordinatorTest {
    @Test
    fun logoutInvokesAuthAndReturnsWelcome() = runBlocking {
        var logoutCalled = false
        val coordinator = AccessLogoutCoordinator {
            logoutCalled = true
        }

        val screen = coordinator.logout()

        assertTrue(logoutCalled)
        assertEquals(AccessScreen.Welcome, screen)
    }

    @Test
    fun logoutFailureStillReturnsWelcome() = runBlocking {
        val coordinator = AccessLogoutCoordinator {
            throw IllegalStateException("backend unavailable")
        }

        val screen = coordinator.logout()

        assertEquals(AccessScreen.Welcome, screen)
    }
}
