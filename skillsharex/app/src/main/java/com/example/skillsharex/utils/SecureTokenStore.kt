package com.example.skillsharex.utils

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore (AES-256-GCM) storage for opaque session tokens.
 *
 * Uses native Android Keystore APIs (minSdk 24+) instead of the deprecated
 * androidx.security:security-crypto library.
 * - Never stores plaintext tokens in SharedPreferences.
 * - Never logs token values.
 * - Fails closed (clears corrupted data and returns null) on Keystore errors.
 */
object SecureTokenStore {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "skillsharex_auth_token_aes_key"
    private const val PREFS_NAME = "skillsharex_secure_auth"
    private const val PREF_TOKEN_BLOB = "enc_token_v1"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private val HEX_64_REGEX = Regex("^[a-fA-F0-9]{64}$")

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedToken: String? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        cachedToken = loadFromKeystore()
    }

    fun getCachedToken(): String? = cachedToken

    fun saveToken(rawToken: String?) {
        val clean = rawToken?.trim()?.lowercase()
        if (clean.isNullOrEmpty() || !HEX_64_REGEX.matches(clean)) {
            clearToken()
            return
        }

        val ctx = appContext ?: run {
            cachedToken = clean
            return
        }

        try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))

            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)

            val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_TOKEN_BLOB, encoded)
                .apply()
            cachedToken = clean
        } catch (_: Exception) {
            clearToken()
        }
    }

    fun clearToken() {
        cachedToken = null
        val ctx = appContext ?: return
        try {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(PREF_TOKEN_BLOB)
                .apply()
        } catch (_: Exception) {
            // Best-effort clear; never throw during logout/401 cleanup
        }
    }

    private fun loadFromKeystore(): String? {
        val ctx = appContext ?: return null
        return try {
            val encoded = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(PREF_TOKEN_BLOB, null)
                ?: return null

            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_BYTES) {
                clearToken()
                return null
            }

            val iv = combined.copyOfRange(0, GCM_IV_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)

            val key = getExistingKey() ?: run {
                clearToken()
                return null
            }

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plaintext = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            if (HEX_64_REGEX.matches(plaintext)) plaintext.lowercase() else {
                clearToken()
                null
            }
        } catch (_: Exception) {
            clearToken()
            null
        }
    }

    private fun getExistingKey(): SecretKey? {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }
}
