package com.cravita.lio.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.cravita.lio.domain.model.ServerCredentials

class CredentialStore(context: Context) {
    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context.applicationContext,
            "lio_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun isConfigured(): Boolean {
        val url = prefs.getString(KEY_URL, "").orEmpty()
        val user = prefs.getString(KEY_USER, "").orEmpty()
        val pass = prefs.getString(KEY_PASS, "").orEmpty()
        return url.isNotBlank() && user.isNotBlank() && pass.isNotBlank()
    }

    fun load(): ServerCredentials = ServerCredentials(
        url = prefs.getString(KEY_URL, "https://lio.cravitaindia.com").orEmpty(),
        username = prefs.getString(KEY_USER, "").orEmpty(),
        password = prefs.getString(KEY_PASS, "").orEmpty()
    )

    fun save(creds: ServerCredentials) {
        prefs.edit()
            .putString(KEY_URL, creds.url.trim().trimEnd('/'))
            .putString(KEY_USER, creds.username.trim())
            .putString(KEY_PASS, creds.password)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_URL = "server_url"
        const val KEY_USER = "username"
        const val KEY_PASS = "password"
    }
}
