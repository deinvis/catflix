package com.catflix.core.sync.google

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GoogleIdTokenVerifierTest {

    private val verifier = GoogleIdTokenVerifier(clock = { 1_700_000_000_000L })
    private val audience = "190917593659-h4alkgq78tuh2bk50lkb56odoi17rc3p.apps.googleusercontent.com"

    private fun claims(
        iss: String = "https://accounts.google.com",
        aud: String = audience,
        exp: Long = 1_700_000_600L,
        sub: String = "1234567890",
        email: String? = "viewer@example.com",
        emailVerified: Boolean = true,
        name: String? = "Alex",
        picture: String? = "https://lh3.googleusercontent.com/a/avatar"
    ) = buildJsonObject {
        put("iss", iss)
        put("aud", aud)
        put("exp", exp)
        put("sub", sub)
        if (email != null) put("email", email)
        put("email_verified", emailVerified)
        if (name != null) put("name", name)
        if (picture != null) put("picture", picture)
    }

    private fun assertInvalid(block: () -> Unit) {
        try {
            block()
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun acceptsValidGoogleIdTokenClaims() {
        val identity = verifier.validateClaims(claims(), audience)
        assertEquals("1234567890", identity.subject)
        assertEquals("viewer@example.com", identity.email)
        assertTrue(identity.emailVerified)
        assertEquals("Alex", identity.displayName)
        assertEquals("https://lh3.googleusercontent.com/a/avatar", identity.avatarUrl)
        assertEquals(1_700_000_600_000L, identity.expiresAtMs)
    }

    @Test
    fun rejectsWrongAudience() {
        assertInvalid { verifier.validateClaims(claims(aud = "some.other.apps.googleusercontent.com"), audience) }
    }

    @Test
    fun rejectsWrongIssuer() {
        assertInvalid { verifier.validateClaims(claims(iss = "https://evil.example.com"), audience) }
    }

    @Test
    fun rejectsExpiredToken() {
        assertInvalid { verifier.validateClaims(claims(exp = 1_699_999_999L), audience) }
    }

    @Test
    fun rejectsMissingSubject() {
        assertInvalid {
            verifier.validateClaims(
                Json.parseToJsonElement(
                    """{"iss":"accounts.google.com","aud":"$audience","exp":1700000600}"""
                ).jsonObject,
                audience
            )
        }
    }

    @Test
    fun reportsEmailVerificationAccurately() {
        assertFalse(verifier.validateClaims(claims(emailVerified = false), audience).emailVerified)
    }
}
