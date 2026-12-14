package app.mobiling.client.access

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

/**
 * Copyright (c) 2025 Oleksandr Tishchenko / Marketing America Corp.
 *
 * Behavioral coverage for Android second-factor-state navigation.
 */
class SecondFactorBehaviorTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun returnToSignInDoesNotLogOut() {
        val gateway = AccessAuthSessionGatewayFixture(
            payload = secondFactorRequiredPayload(),
        )

        composeRule.setAccessShell(gateway)

        composeRule
            .onNodeWithText("Enter your authenticator or recovery code to finish signing in.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Return to sign in").performClick()

        composeRule.assertSignInDisplayed()
        check(gateway.logoutCalls == 0)
    }

    @Test
    fun useDifferentAccessLogsOutAndReturnsToGuestEntry() {
        val gateway = AccessAuthSessionGatewayFixture(
            payload = secondFactorRequiredPayload(),
        )

        composeRule.setAccessShell(gateway)

        composeRule.onNodeWithText("Use different access").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { gateway.logoutCalls == 1 }
        composeRule.assertGuestEntryDisplayed(includeRegistrationAction = true)
    }

    @Test
    fun logoutFailureStillReturnsSecondFactorUserToGuestEntry() {
        val gateway = AccessAuthSessionGatewayFixture(
            payload = secondFactorRequiredPayload(),
            logoutFailure = IllegalStateException("logout unavailable"),
        )

        composeRule.setAccessShell(gateway)

        composeRule.onNodeWithText("Use different access").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { gateway.logoutCalls == 1 }
        composeRule.assertGuestEntryDisplayed()
    }
}
