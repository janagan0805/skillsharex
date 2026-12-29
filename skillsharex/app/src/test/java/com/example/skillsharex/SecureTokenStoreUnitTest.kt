package com.example.skillsharex

import com.example.skillsharex.model.LoginResponse
import com.example.skillsharex.network.AuthEvents
import com.example.skillsharex.utils.SecureTokenStore
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for Phase 2 Android auth helpers (no AndroidKeyStore required).
 * Full AndroidKeyStore AES-256-GCM persistence tests live in androidTest/SecureTokenStoreInstrumentedTest.kt.
 */
class SecureTokenStoreUnitTest {

    @After
    fun tearDown() {
        SecureTokenStore.clearToken()
    }

    @Test
    fun acceptsValid64HexTokenAndNormalizesLowercase() {
        val raw = "A".repeat(64)
        SecureTokenStore.saveToken(raw)
        assertEquals("a".repeat(64), SecureTokenStore.getCachedToken())
    }

    @Test
    fun rejectsInvalidOrMalformedTokensFailClosed() {
        val valid = "0123456789abcdef".repeat(4)
        SecureTokenStore.saveToken(valid)
        assertEquals(valid, SecureTokenStore.getCachedToken())

        listOf(
            null,
            "",
            "   ",
            "short",
            "z".repeat(64),
            "a".repeat(63),
            "a".repeat(65),
            "Bearer $valid"
        ).forEach { bad ->
            SecureTokenStore.saveToken(valid)
            SecureTokenStore.saveToken(bad)
            assertNull("Expected invalid token to clear cache: $bad", SecureTokenStore.getCachedToken())
        }
    }

    @Test
    fun clearTokenRemovesCachedToken() {
        val valid = "f".repeat(64)
        SecureTokenStore.saveToken(valid)
        assertNotNull(SecureTokenStore.getCachedToken())
        SecureTokenStore.clearToken()
        assertNull(SecureTokenStore.getCachedToken())
    }

    @Test
    fun authEventsEmitsUnauthorizedSignal() = runBlocking {
        var received = false
        val job = launch {
            AuthEvents.unauthorized.first()
            received = true
        }
        kotlinx.coroutines.yield()
        AuthEvents.notifyUnauthorized()
        job.join()
        assertTrue(received)
    }

    @Test
    fun loginResponseParsesWithAndWithoutTokenFields() {
        val withToken = """
            {
              "status": "success",
              "message": "Login successful",
              "user": {
                "id": 7,
                "full_name": "QA User",
                "role": "learner",
                "email": "qa@example.test",
                "profil_image": ""
              },
              "token": "${"b".repeat(64)}",
              "token_type": "Bearer",
              "expires_in": 604800
            }
        """.trimIndent()
        val parsed = Gson().fromJson(withToken, LoginResponse::class.java)
        assertEquals("success", parsed.status)
        assertEquals("b".repeat(64), parsed.token)
        assertEquals("Bearer", parsed.token_type)
        assertEquals(604800L, parsed.expires_in)

        val legacyNoToken = """
            {
              "status": "error",
              "message": "Invalid password"
            }
        """.trimIndent()
        val legacyParsed = Gson().fromJson(legacyNoToken, LoginResponse::class.java)
        assertEquals("error", legacyParsed.status)
        assertNull(legacyParsed.token)
        assertNull(legacyParsed.token_type)
        assertNull(legacyParsed.expires_in)
    }
}
