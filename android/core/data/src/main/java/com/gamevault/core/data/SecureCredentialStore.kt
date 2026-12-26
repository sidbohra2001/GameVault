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

data class SteamCredentials(
    val apiKey: String,
    val steamIdInput: String,
    val resolvedSteamId64: String = "",
    val personaName: String = "",
    val avatarUrl: String = "",
    val profileUrl: String = ""
) {
    val isComplete: Boolean
        get() = apiKey.isNotBlank() && steamIdInput.isNotBlank()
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

    fun loadSteamCredentials(): SteamCredentials? {
        val apiKey = decrypt(prefs.getString(KEY_STEAM_API_KEY, null)) ?: return null
        val steamInput = decrypt(prefs.getString(KEY_STEAM_ID_INPUT, null)) ?: return null
        if (apiKey.isBlank() || steamInput.isBlank()) return null
        val id64 = decrypt(prefs.getString(KEY_STEAM_ID64, null)).orEmpty()
        val persona = decrypt(prefs.getString(KEY_STEAM_PERSONA, null)).orEmpty()
        val avatar = decrypt(prefs.getString(KEY_STEAM_AVATAR, null)).orEmpty()
        val profileUrl = decrypt(prefs.getString(KEY_STEAM_PROFILE_URL, null)).orEmpty()
        return SteamCredentials(apiKey, steamInput, id64, persona, avatar, profileUrl)
    }

    fun hasSteamCredentials(): Boolean = loadSteamCredentials()?.isComplete == true

    fun saveSteamCredentials(
        apiKey: String,
        steamIdInput: String,
        resolvedSteamId64: String = "",
        personaName: String = "",
        avatarUrl: String = "",
        profileUrl: String = ""
    ) {
        val cleanKey = apiKey.trim()
        val cleanInput = steamIdInput.trim()
        require(cleanKey.isNotEmpty() && cleanInput.isNotEmpty()) {
            "Both Steam API Key and Steam Profile/ID are required."
        }
        val editor = prefs.edit()
            .putString(KEY_STEAM_API_KEY, encrypt(cleanKey))
            .putString(KEY_STEAM_ID_INPUT, encrypt(cleanInput))
        if (resolvedSteamId64.isNotBlank()) editor.putString(KEY_STEAM_ID64, encrypt(resolvedSteamId64.trim()))
        if (personaName.isNotBlank()) editor.putString(KEY_STEAM_PERSONA, encrypt(personaName.trim()))
        if (avatarUrl.isNotBlank()) editor.putString(KEY_STEAM_AVATAR, encrypt(avatarUrl.trim()))
        if (profileUrl.isNotBlank()) editor.putString(KEY_STEAM_PROFILE_URL, encrypt(profileUrl.trim()))
        editor.apply()
    }

    fun clearSteamCredentials() {
        prefs.edit()
            .remove(KEY_STEAM_API_KEY)
            .remove(KEY_STEAM_ID_INPUT)
            .remove(KEY_STEAM_ID64)
            .remove(KEY_STEAM_PERSONA)
            .remove(KEY_STEAM_AVATAR)
            .remove(KEY_STEAM_PROFILE_URL)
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
        private const val KEY_STEAM_API_KEY = "enc_steam_api_key"
        private const val KEY_STEAM_ID_INPUT = "enc_steam_id_input"
        private const val KEY_STEAM_ID64 = "enc_steam_id64"
        private const val KEY_STEAM_PERSONA = "enc_steam_persona"
        private const val KEY_STEAM_AVATAR = "enc_steam_avatar"
        private const val KEY_STEAM_PROFILE_URL = "enc_steam_profile_url"
    }
}
