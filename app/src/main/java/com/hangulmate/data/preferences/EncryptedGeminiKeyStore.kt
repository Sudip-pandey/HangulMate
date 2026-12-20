package com.hangulmate.data.preferences

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.hangulmate.domain.repository.GeminiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [GeminiKeyStore] backed by EncryptedSharedPreferences (Tink):
 * MasterKey AES256_GCM, key encryption AES256_SIV, value encryption
 * AES256_GCM. The key never lives in plain storage, and this class
 * never logs it.
 *
 * Startup safety (Oppo A92 white-screen report): construction does NO
 * Keystore/Tink work. This store is created while the first screen's
 * ViewModel graph is built, and eager EncryptedSharedPreferences
 * creation on the main thread is a known device-specific crash/hang
 * (Keystore failures, corrupted keyset after restore). The encrypted
 * prefs are created lazily on first use, on IO, guarded: a failure
 * deletes the corrupted prefs file and retries once; if it still
 * fails, the store behaves as "no key saved" instead of crashing.
 * The key is never downgraded to plain storage.
 */
class EncryptedGeminiKeyStore(context: Context) : GeminiKeyStore {

    private val appContext: Context = context.applicationContext

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var prefsUnavailable: Boolean = false

    private fun encryptedPrefs(): SharedPreferences? {
        prefs?.let { return it }
        if (prefsUnavailable) return null
        return synchronized(this) {
            prefs?.let { return it }
            if (prefsUnavailable) return null
            val created = runCatching { createPrefs() }
                .recoverCatching {
                    // Corrupted keyset / restored backup: drop the file
                    // and retry once with a fresh keyset.
                    Log.e(TAG, "Encrypted prefs failed, resetting key store", it)
                    appContext.deleteSharedPreferences(PREFS_NAME)
                    createPrefs()
                }
                .onFailure {
                    Log.e(TAG, "Encrypted prefs unavailable on this device", it)
                    prefsUnavailable = true
                }
                .getOrNull()
            prefs = created
            created
        }
    }

    private fun createPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    override suspend fun getKey(): String? = withContext(Dispatchers.IO) {
        runCatching {
            encryptedPrefs()?.getString(KEY_API_KEY, null)?.takeIf { it.isNotBlank() }
        }.onFailure { Log.e(TAG, "Reading Gemini key failed", it) }.getOrNull()
    }

    override suspend fun hasKey(): Boolean = getKey() != null

    override suspend fun saveKey(key: String) = withContext(Dispatchers.IO) {
        val trimmed = key.trim()
        val store = encryptedPrefs()
            ?: throw IllegalStateException(
                "Secure key storage is unavailable on this device",
            )
        if (trimmed.isEmpty()) {
            store.edit().remove(KEY_API_KEY).apply()
        } else {
            store.edit().putString(KEY_API_KEY, trimmed).apply()
        }
    }

    override suspend fun clearKey() = withContext(Dispatchers.IO) {
        runCatching { encryptedPrefs()?.edit()?.remove(KEY_API_KEY)?.apply() }
        Unit
    }

    companion object {
        private const val TAG = "GeminiKeyStore"
        private const val PREFS_NAME = "hangulmate_gemini_key"
        private const val KEY_API_KEY = "gemini_api_key"
    }
}
