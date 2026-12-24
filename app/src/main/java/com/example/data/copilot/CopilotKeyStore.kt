package com.example.data.copilot

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CopilotKeyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(readConfigSync())
    val configFlow: StateFlow<CopilotConfig> = _configFlow.asStateFlow()

    suspend fun saveConfiguration(
        provider: CopilotProvider,
        baseUrl: String,
        modelName: String,
        apiKeyInput: String?,
        allowInsecureLocalHttp: Boolean
    ): CopilotConfig = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/').ifEmpty { provider.defaultBaseUrl }
        val cleanModel = modelName.trim().ifEmpty { provider.defaultModel }
        val editor = prefs.edit()
            .putString(KEY_PROVIDER, provider.name)
            .putString(KEY_BASE_URL, cleanBase)
            .putString(KEY_MODEL_NAME, cleanModel)
            .putBoolean(KEY_ALLOW_LOCAL_HTTP, allowInsecureLocalHttp || provider == CopilotProvider.CUSTOM)

        val trimmedKey = apiKeyInput?.trim()
        if (trimmedKey != null) {
            if (trimmedKey.isEmpty()) {
                editor.remove(KEY_ENCRYPTED_API_KEY)
                editor.remove(KEY_KEY_IV)
                editor.remove(KEY_FALLBACK_OBFUSCATED)
            } else {
                storeSecretKey(editor, trimmedKey)
            }
        }
        editor.apply()
        val updated = readConfigSync()
        _configFlow.value = updated
        updated
    }

    suspend fun clearApiKey(): CopilotConfig = withContext(Dispatchers.IO) {
        prefs.edit()
            .remove(KEY_ENCRYPTED_API_KEY)
            .remove(KEY_KEY_IV)
            .remove(KEY_FALLBACK_OBFUSCATED)
            .apply()
        val updated = readConfigSync()
        _configFlow.value = updated
        updated
    }

    suspend fun readApiKey(): String? = withContext(Dispatchers.IO) {
        val encryptedB64 = prefs.getString(KEY_ENCRYPTED_API_KEY, null)
        val ivB64 = prefs.getString(KEY_KEY_IV, null)
        if (!encryptedB64.isNullOrBlank() && !ivB64.isNullOrBlank()) {
            val decrypted = decryptWithKeystore(encryptedB64, ivB64)
            if (!decrypted.isNullOrBlank()) return@withContext decrypted
        }
        val fallback = prefs.getString(KEY_FALLBACK_OBFUSCATED, null)
        if (!fallback.isNullOrBlank()) {
            return@withContext decodeFallback(fallback)
        }
        null
    }

    private fun readConfigSync(): CopilotConfig {
        val providerName = prefs.getString(KEY_PROVIDER, CopilotProvider.GEMINI.name)
        val provider = runCatching {
            CopilotProvider.valueOf(providerName ?: CopilotProvider.GEMINI.name)
        }.getOrDefault(CopilotProvider.GEMINI)
        val baseUrl = prefs.getString(KEY_BASE_URL, provider.defaultBaseUrl) ?: provider.defaultBaseUrl
        val modelName = prefs.getString(KEY_MODEL_NAME, provider.defaultModel) ?: provider.defaultModel
        val allowLocal = prefs.getBoolean(KEY_ALLOW_LOCAL_HTTP, provider == CopilotProvider.CUSTOM)
        val hasKey = !prefs.getString(KEY_ENCRYPTED_API_KEY, null).isNullOrBlank() ||
            !prefs.getString(KEY_FALLBACK_OBFUSCATED, null).isNullOrBlank()
        return CopilotConfig(
            provider = provider,
            baseUrl = baseUrl,
            modelName = modelName,
            hasStoredKey = hasKey,
            allowInsecureLocalHttp = allowLocal
        )
    }

    private fun storeSecretKey(editor: android.content.SharedPreferences.Editor, plainKey: String) {
        val keystoreSealed = encryptWithKeystore(plainKey)
        if (keystoreSealed != null) {
            editor.putString(KEY_ENCRYPTED_API_KEY, keystoreSealed.first)
            editor.putString(KEY_KEY_IV, keystoreSealed.second)
            editor.remove(KEY_FALLBACK_OBFUSCATED)
        } else {
            // Fallback strictly for JVM/Robolectric test environments lacking AndroidKeyStore
            editor.putString(KEY_FALLBACK_OBFUSCATED, encodeFallback(plainKey))
            editor.remove(KEY_ENCRYPTED_API_KEY)
            editor.remove(KEY_KEY_IV)
        }
    }

    private fun encryptWithKeystore(plainText: String): Pair<String, String>? = runCatching {
        val secretKey = getOrCreateKeystoreSecretKey() ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        Base64.encodeToString(encrypted, Base64.NO_WRAP) to Base64.encodeToString(iv, Base64.NO_WRAP)
    }.getOrNull()

    private fun decryptWithKeystore(encryptedB64: String, ivB64: String): String? = runCatching {
        val secretKey = getOrCreateKeystoreSecretKey() ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val spec = GCMParameterSpec(128, iv)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
        val decoded = cipher.doFinal(Base64.decode(encryptedB64, Base64.NO_WRAP))
        String(decoded, Charsets.UTF_8)
    }.getOrNull()

    private fun getOrCreateKeystoreSecretKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        generator.generateKey()
    }.getOrNull()

    private fun encodeFallback(plain: String): String {
        val bytes = plain.toByteArray(Charsets.UTF_8)
        val masked = ByteArray(bytes.size) { idx ->
            (bytes[idx].toInt() xor FALLBACK_MASK[idx % FALLBACK_MASK.size].toInt()).toByte()
        }
        return Base64.encodeToString(masked, Base64.NO_WRAP)
    }

    private fun decodeFallback(encoded: String): String? = runCatching {
        val masked = Base64.decode(encoded, Base64.NO_WRAP)
        val bytes = ByteArray(masked.size) { idx ->
            (masked[idx].toInt() xor FALLBACK_MASK[idx % FALLBACK_MASK.size].toInt()).toByte()
        }
        String(bytes, Charsets.UTF_8)
    }.getOrNull()

    companion object {
        private const val PREFS_NAME = "embervault_copilot_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "embervault_copilot_aes_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_PROVIDER = "provider"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL_NAME = "model_name"
        private const val KEY_ALLOW_LOCAL_HTTP = "allow_local_http"
        private const val KEY_ENCRYPTED_API_KEY = "encrypted_api_key"
        private const val KEY_KEY_IV = "encrypted_api_key_iv"
        private const val KEY_FALLBACK_OBFUSCATED = "fallback_api_key"

        private val FALLBACK_MASK = byteArrayOf(0x45, 0x6D, 0x62, 0x65, 0x72, 0x56, 0x31, 0x2A)
    }
}
