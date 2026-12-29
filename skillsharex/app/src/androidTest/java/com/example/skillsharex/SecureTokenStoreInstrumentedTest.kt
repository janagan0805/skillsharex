package com.example.skillsharex

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.skillsharex.utils.SecureTokenStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation tests verifying real AndroidKeyStore AES-256-GCM encryption,
 * ciphertext-only storage, restart persistence, and fail-closed corruption handling.
 */
@RunWith(AndroidJUnit4::class)
class SecureTokenStoreInstrumentedTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        SecureTokenStore.init(context)
        SecureTokenStore.clearToken()
    }

    @After
    fun tearDown() {
        SecureTokenStore.clearToken()
    }

    @Test
    fun encryptsPersistsAcrossReinitAndNeverStoresPlaintext() {
        val rawToken = "a1b2c3d4e5f60718".repeat(4)
        SecureTokenStore.saveToken(rawToken)

        val prefs = context.getSharedPreferences("skillsharex_secure_auth", Context.MODE_PRIVATE)
        val storedBlob = prefs.getString("enc_token_v1", null)
        assertNotNull("Expected encrypted token blob in MODE_PRIVATE prefs", storedBlob)
        assertFalse("Plaintext token must NEVER be stored in SharedPreferences", storedBlob!!.contains(rawToken))

        // Simulate app restart by re-initializing from AndroidKeyStore
        SecureTokenStore.init(context)
        assertEquals(rawToken, SecureTokenStore.getCachedToken())
    }

    @Test
    fun corruptedCiphertextFailsClosedAndClearsStoredBlob() {
        val prefs = context.getSharedPreferences("skillsharex_secure_auth", Context.MODE_PRIVATE)
        prefs.edit().putString("enc_token_v1", "!!!corrupted-not-base64!!!").commit()

        SecureTokenStore.init(context)
        assertNull(SecureTokenStore.getCachedToken())
        assertNull(prefs.getString("enc_token_v1", null))
    }

    @Test
    fun clearTokenDeletesBothCacheAndEncryptedBlob() {
        val rawToken = "fedcba9876543210".repeat(4)
        SecureTokenStore.saveToken(rawToken)
        SecureTokenStore.clearToken()

        val prefs = context.getSharedPreferences("skillsharex_secure_auth", Context.MODE_PRIVATE)
        assertNull(SecureTokenStore.getCachedToken())
        assertNull(prefs.getString("enc_token_v1", null))
    }
}
