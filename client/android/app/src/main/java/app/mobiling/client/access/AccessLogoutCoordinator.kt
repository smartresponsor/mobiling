package app.mobiling.client.access

internal class AccessLogoutCoordinator(
    private val logoutAction: suspend () -> Unit,
) {
    suspend fun logout(): AccessScreen {
        try {
            logoutAction()
        } catch (_: Exception) {
        }

        return AccessScreen.Welcome
    }
}
