package com.nuvio.app.features.trakt

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TraktAuthRepositoryTest {

    @Test
    fun `HTTP 400 permanently invalidates a rejected refresh token`() {
        assertEquals(
            TraktTokenRefreshResponseAction.INVALIDATE,
            traktTokenRefreshResponseAction(400),
        )
    }

    @Test
    fun `successful token responses are accepted`() {
        assertEquals(
            TraktTokenRefreshResponseAction.ACCEPT,
            traktTokenRefreshResponseAction(200),
        )
        assertEquals(
            TraktTokenRefreshResponseAction.ACCEPT,
            traktTokenRefreshResponseAction(201),
        )
    }

    @Test
    fun `auth flow keeps the secret flow only when a client secret is configured`() {
        assertEquals(
            TraktAuthFlow.CONFIDENTIAL_CLIENT,
            traktAuthFlow(clientId = "client-id", clientSecret = "client-secret"),
        )
        assertEquals(
            TraktAuthFlow.PKCE,
            traktAuthFlow(clientId = "client-id", clientSecret = ""),
        )
        assertNull(traktAuthFlow(clientId = "", clientSecret = "client-secret"))
        assertNull(traktAuthFlow(clientId = "  ", clientSecret = ""))
    }

    @Test
    fun `pkce challenge matches the RFC 7636 example`() {
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            traktPkceChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
        )
    }

    @Test
    fun `authorization url carries the pkce challenge only in the pkce flow`() {
        val pkceUrl = buildTraktAuthorizationUrl(
            authorizeUrl = "https://auth.trakt.tv/oauth/authorize",
            clientId = "client-id",
            redirectUri = "nuvio://auth/trakt",
            state = "state-123",
            pkceChallenge = "challenge-xyz",
        )
        assertTrue(pkceUrl.contains("&code_challenge=challenge-xyz"))
        assertTrue(pkceUrl.contains("&code_challenge_method=S256"))
        assertTrue(pkceUrl.contains("state=state-123"))

        val legacyUrl = buildTraktAuthorizationUrl(
            authorizeUrl = "https://trakt.tv/oauth/authorize",
            clientId = "client-id",
            redirectUri = "nuvio://auth/trakt",
            state = "state-123",
            pkceChallenge = null,
        )
        assertFalse(legacyUrl.contains("code_challenge"))
    }

    @Test
    fun `oauth state is 43-char base64url from secure randomness and unique per call`() {
        val first = generateTraktOauthState()
        val second = generateTraktOauthState()

        assertEquals(43, first.length)
        assertTrue(first.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertFalse(first == second)
    }

    @Test
    fun `state comparison accepts only the exact expected value`() {
        assertTrue(traktStateEquals("state-123", "state-123"))
        assertTrue(traktStateEquals("", ""))
        assertFalse(traktStateEquals("state-123", "state-124"))
        assertFalse(traktStateEquals("state-123", "state-12"))
        assertFalse(traktStateEquals("state-12", "state-123"))
        assertFalse(traktStateEquals("state-123", ""))
    }

    @Test
    fun `oauth error description is extracted from token error bodies`() {
        assertEquals(
            "invalid code_verifier",
            traktOAuthErrorDescription("""{"error":"invalid_grant","error_description":"invalid code_verifier"}"""),
        )
        assertEquals(
            "invalid_grant",
            traktOAuthErrorDescription("""{"error":"invalid_grant"}"""),
        )
        assertEquals(null, traktOAuthErrorDescription("not json"))
        assertEquals(null, traktOAuthErrorDescription("""{"access_token":"x"}"""))
    }

    @Test
    fun `non-400 failures preserve credentials for a later attempt`() {
        listOf(401, 429, 500, 503).forEach { status ->
            assertEquals(
                TraktTokenRefreshResponseAction.TRANSIENT_FAILURE,
                traktTokenRefreshResponseAction(status),
            )
        }
    }
}
