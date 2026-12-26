package com.gamevault.core.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class TwitchCredentials(
    val clientId: String,
    val clientSecret: String
) {
    val isComplete: Boolean
        get() = clientId.isNotBlank() && clientSecret.isNotBlank()
}

/**
 * Encrypts and stores Twitch Client-ID and Client-Secret locally on-device using
 * Android Keystore (AES-256-GCM). Plaintext values are never written to disk or logged.
 */
class SecureCredentialStore(
    context: Context,
    private val buildConfigClientId: String = "",
    private val buildConfigClientSecret: String = ""
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCredentials(): TwitchCredentials? {
        val storedId = decrypt(prefs.getString(KEY_CLIENT_ID, null))
        val storedSecret = decrypt(prefs.getString(KEY_CLIENT_SECRET, null))
        if (!storedId.isNullOrBlank() && !storedSecret.isNullOrBlank()) {
            return TwitchCredentials(storedId, storedSecret)
        }
        if (buildConfigClientId.isNotBlank() && buildConfigClientSecret.isNotBlank()) {
            return TwitchCredentials(buildConfigClientId.trim(), buildConfigClientSecret.trim())
        }
        return null
    }

    fun hasCredentials(): Boolean = loadCredentials()?.isComplete == true

    fun hasStoredDeviceCredentials(): Boolean {
        val id = decrypt(prefs.getString(KEY_CLIENT_ID, null))
        val secret = decrypt(prefs.getString(KEY_CLIENT_SECRET, null))
        return !id.isNullOrBlank() && !secret.isNullOrBlank()
    }

    fun saveCredentials(clientId: String, clientSecret: String) {
        val cleanId = clientId.trim()
        val cleanSecret = clientSecret.trim()
        require(cleanId.isNotEmpty() && cleanSecret.isNotEmpty()) {
            "Both Client-ID and Client-Secret are required."
        }
        prefs.edit()
            .putString(KEY_CLIENT_ID, encrypt(cleanId))
            .putString(KEY_CLIENT_SECRET, encrypt(cleanSecret))
            .apply()
    }

    fun clearCredentials() {
        prefs.edit()
            .remove(KEY_CLIENT_ID)
            .remove(KEY_CLIENT_SECRET)
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        keyStore.getKey(KEY_ALIAS, null)?.let { return it as SecretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun decrypt(packed: String?): String? {
        if (packed.isNullOrBlank()) return null
        val parts = packed.split(":", limit = 2)
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    companion object {
        const val PREFS_NAME = "gamevault_secure_prefs"
        private const val KEY_ALIAS = "gamevault_twitch_creds_aes256"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val KEY_CLIENT_ID = "enc_twitch_client_id"
        private const val KEY_CLIENT_SECRET = "enc_twitch_client_secret"
    }
}
