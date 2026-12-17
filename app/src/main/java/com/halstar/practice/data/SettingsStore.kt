package com.halstar.practice.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("shuati_settings", Context.MODE_PRIVATE)
    private val securePrefs = appContext.getSharedPreferences("shuati_secure", Context.MODE_PRIVATE)

    fun getSettings(): AiSettings {
        val mode = prefs.getString("ai_mode", AiSettings.MODE_DEEPSEEK) ?: AiSettings.MODE_DEEPSEEK
        val defaultBase = if (mode == AiSettings.MODE_DEEPSEEK) {
            AiSettings.DEFAULT_DEEPSEEK_BASE
        } else {
            AiSettings.DEFAULT_CUSTOM_BASE
        }
        val defaultModel = if (mode == AiSettings.MODE_DEEPSEEK) {
            AiSettings.DEFAULT_DEEPSEEK_MODEL
        } else {
            AiSettings.DEFAULT_CUSTOM_MODEL
        }
        val storedModel = prefs.getString("ai_model", defaultModel) ?: defaultModel
        val model = if (mode == AiSettings.MODE_DEEPSEEK && storedModel == "deepseek-chat") {
            AiSettings.DEFAULT_DEEPSEEK_MODEL
        } else {
            storedModel
        }
        return AiSettings(
            mode = mode,
            baseUrl = prefs.getString("ai_base_url", defaultBase) ?: defaultBase,
            model = model,
            hasApiKey = securePrefs.contains(KEY_BLOB),
        )
    }

    fun saveSettings(mode: String, baseUrl: String, model: String) {
        prefs.edit()
            .putString("ai_mode", mode)
            .putString("ai_base_url", baseUrl)
            .putString("ai_model", model)
            .apply()
    }

    fun saveApiKey(apiKey: String) {
        val normalized = apiKey.trim()
        require(normalized.isNotEmpty()) { "API key 不能为空" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(normalized.toByteArray(Charsets.UTF_8))
        val blob = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        securePrefs.edit().putString(KEY_BLOB, blob).apply()
    }

    fun getApiKey(): String? {
        val blob = securePrefs.getString(KEY_BLOB, null) ?: return null
        return runCatching {
            val parts = blob.split(":")
            if (parts.size != 2) return@runCatching null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }

    fun clearApiKey() {
        securePrefs.edit().remove(KEY_BLOB).apply()
    }

    fun getPracticeIndex(key: String): Int = prefs.getInt("practice_$key", 0)

    fun savePracticeIndex(key: String, index: Int) {
        prefs.edit().putInt("practice_$key", index).apply()
    }

    fun resetPracticeIndex(key: String) {
        prefs.edit().remove("practice_$key").apply()
    }

    fun isBuiltinSeeded(): Boolean = prefs.getBoolean("builtin_seeded", false)

    fun markBuiltinSeeded() {
        prefs.edit().putBoolean("builtin_seeded", true).apply()
    }

    fun isHideBuiltin(): Boolean = prefs.getBoolean("hide_builtin", false)

    fun setHideBuiltin(hidden: Boolean) {
        prefs.edit().putBoolean("hide_builtin", hidden).apply()
    }

    fun getThemeMode(): String = prefs.getString("theme_mode", ThemeModes.SYSTEM) ?: ThemeModes.SYSTEM

    fun setThemeMode(mode: String) {
        val normalized = when (mode) {
            ThemeModes.LIGHT, ThemeModes.DARK -> mode
            else -> ThemeModes.SYSTEM
        }
        prefs.edit().putString("theme_mode", normalized).apply()
    }

    fun getUpdateInterval(): String = prefs.getString("update_interval", UpdateIntervals.OFF) ?: UpdateIntervals.OFF

    fun setUpdateInterval(value: String) {
        val normalized = when (value) {
            UpdateIntervals.OFF, UpdateIntervals.DAYS_15, UpdateIntervals.MONTHS_3 -> value
            else -> UpdateIntervals.OFF
        }
        prefs.edit().putString("update_interval", normalized).apply()
    }

    fun getLastUpdateCheck(): Long = prefs.getLong("update_last_check", 0L)

    fun setLastUpdateCheck(timestamp: Long) {
        prefs.edit().putLong("update_last_check", timestamp).apply()
    }

    fun getExamOptions(): ExamOptions = ExamOptions(
        shuffle = prefs.getBoolean("exam_shuffle", true),
        sampleMode = prefs.getString("exam_sample_mode", "all") ?: "all",
        sampleValue = prefs.getInt("exam_sample_value", 0),
    )

    fun saveExamOptions(options: ExamOptions) {
        prefs.edit()
            .putBoolean("exam_shuffle", options.shuffle)
            .putString("exam_sample_mode", options.sampleMode)
            .putInt("exam_sample_value", options.sampleValue)
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEY_ALIAS = "shuati_api_key"
        const val KEY_BLOB = "api_key_blob"
    }
}

object UpdateIntervals {
    const val OFF = "off"
    const val DAYS_15 = "15d"
    const val MONTHS_3 = "90d"
}

object ThemeModes {
    const val LIGHT = "light"
    const val DARK = "dark"
    const val SYSTEM = "system"
}
