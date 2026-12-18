package com.audiocapture.subs.settings

import android.content.Context
import com.audiocapture.subs.language.Language
import com.audiocapture.subs.language.SupportedLanguages

/** Persistent user configuration backed by SharedPreferences. */
class AppSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var sourceLanguage: Language
        get() = SupportedLanguages.fromCode(prefs.getString(KEY_SOURCE, null))
            ?: SupportedLanguages.HEBREW
        set(value) = prefs.edit().putString(KEY_SOURCE, value.code).apply()

    var targetLanguage: Language
        get() = SupportedLanguages.fromCode(prefs.getString(KEY_TARGET, null))
            ?: SupportedLanguages.ENGLISH
        set(value) = prefs.edit().putString(KEY_TARGET, value.code).apply()

    var apiKey: String
        get() = prefs.getString(KEY_API_KEY, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_API_KEY, value.trim()).apply()

    var apiBaseUrl: String
        get() = prefs.getString(KEY_BASE_URL, null) ?: DEFAULT_BASE_URL
        set(value) = prefs.edit()
            .putString(KEY_BASE_URL, value.trim().ifEmpty { DEFAULT_BASE_URL })
            .apply()

    var transcriptionModel: String
        get() = prefs.getString(KEY_MODEL, null) ?: DEFAULT_MODEL
        set(value) = prefs.edit()
            .putString(KEY_MODEL, value.trim().ifEmpty { DEFAULT_MODEL })
            .apply()

    var showOriginalText: Boolean
        get() = prefs.getBoolean(KEY_SHOW_ORIGINAL, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_ORIGINAL, value).apply()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_MODEL = "whisper-1"

        private const val PREFS_NAME = "live_subs_settings"
        private const val KEY_SOURCE = "source_language"
        private const val KEY_TARGET = "target_language"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_BASE_URL = "api_base_url"
        private const val KEY_MODEL = "transcription_model"
        private const val KEY_SHOW_ORIGINAL = "show_original"
    }
}
