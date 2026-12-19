package com.audiocapture.subs.settings

import android.content.Context
import android.content.SharedPreferences
import com.audiocapture.subs.language.Language
import com.audiocapture.subs.language.SupportedLanguages
import com.audiocapture.subs.overlay.OverlayTheme
import com.audiocapture.subs.provider.ProviderCatalog
import com.audiocapture.subs.provider.TranscriptionProvider
import com.audiocapture.subs.transcription.ProviderConfig

/** Persistent user configuration backed by SharedPreferences. */
class AppSettings(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateLegacyProviderSettings()
    }

    // region Languages

    var sourceLanguage: Language
        get() = SupportedLanguages.fromCode(prefs.getString(KEY_SOURCE, null)) ?: SupportedLanguages.HEBREW
        set(value) = prefs.edit().putString(KEY_SOURCE, value.code).apply()

    var targetLanguage: Language
        get() = SupportedLanguages.fromCode(prefs.getString(KEY_TARGET, null))?.takeUnless { it.isAuto }
            ?: SupportedLanguages.ENGLISH
        set(value) = prefs.edit().putString(KEY_TARGET, value.code).apply()

    // endregion

    // region Transcription provider

    var provider: TranscriptionProvider
        get() = ProviderCatalog.byId(prefs.getString(KEY_PROVIDER, null)) ?: ProviderCatalog.DEFAULT
        set(value) = prefs.edit().putString(KEY_PROVIDER, value.id).apply()

    /** Keys are stored per provider, so switching providers never loses one. */
    fun apiKey(provider: TranscriptionProvider): String =
        prefs.getString(keyFor(KEY_API_KEY_PREFIX, provider), "").orEmpty()

    fun setApiKey(provider: TranscriptionProvider, key: String) =
        prefs.edit().putString(keyFor(KEY_API_KEY_PREFIX, provider), key.trim()).apply()

    fun model(provider: TranscriptionProvider): String =
        prefs.getString(keyFor(KEY_MODEL_PREFIX, provider), null)?.takeIf { it.isNotBlank() }
            ?: provider.defaultModel

    fun setModel(provider: TranscriptionProvider, model: String) =
        prefs.edit().putString(keyFor(KEY_MODEL_PREFIX, provider), model.trim()).apply()

    var customBaseUrl: String
        get() = prefs.getString(KEY_CUSTOM_BASE_URL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_CUSTOM_BASE_URL, value.trim()).apply()

    fun config(provider: TranscriptionProvider = this.provider) = ProviderConfig(
        provider = provider,
        apiKey = apiKey(provider),
        model = model(provider),
        baseUrl = provider.baseUrl ?: customBaseUrl,
    )

    /** True when the selected provider has everything it needs to run. */
    fun isProviderReady(provider: TranscriptionProvider = this.provider): Boolean {
        val config = config(provider)
        return config.apiKey.isNotBlank() && config.model.isNotBlank() && config.baseUrl.isNotBlank()
    }

    /** Provider id whose key passed the last connection test, cleared when the key changes. */
    var verifiedProviderKey: String?
        get() = prefs.getString(KEY_VERIFIED, null)
        set(value) = prefs.edit().putString(KEY_VERIFIED, value).apply()

    fun verificationToken(provider: TranscriptionProvider = this.provider): String {
        val config = config(provider)
        return "${provider.id}|${config.model}|${config.baseUrl}|${config.apiKey.hashCode()}"
    }

    // endregion

    // region Subtitles appearance

    var showOriginalText: Boolean
        get() = prefs.getBoolean(KEY_SHOW_ORIGINAL, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_ORIGINAL, value).apply()

    var subtitleTextSizeSp: Float
        get() = prefs.getFloat(KEY_TEXT_SIZE, DEFAULT_TEXT_SIZE_SP)
        set(value) = prefs.edit()
            .putFloat(KEY_TEXT_SIZE, value.coerceIn(MIN_TEXT_SIZE_SP, MAX_TEXT_SIZE_SP))
            .apply()

    var overlayTheme: OverlayTheme
        get() = OverlayTheme.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, null) }
            ?: OverlayTheme.DARK
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    /** Hide subtitles and shrink to a bubble when nobody is speaking. */
    var compactWhenQuiet: Boolean
        get() = prefs.getBoolean(KEY_COMPACT, true)
        set(value) = prefs.edit().putBoolean(KEY_COMPACT, value).apply()

    var saveHistory: Boolean
        get() = prefs.getBoolean(KEY_SAVE_HISTORY, true)
        set(value) = prefs.edit().putBoolean(KEY_SAVE_HISTORY, value).apply()

    /** Last overlay window position and width in pixels; null until the user moves it. */
    var overlayBounds: OverlayBounds?
        get() {
            if (!prefs.contains(KEY_OVERLAY_X)) return null
            return OverlayBounds(
                x = prefs.getInt(KEY_OVERLAY_X, 0),
                y = prefs.getInt(KEY_OVERLAY_Y, 0),
                width = prefs.getInt(KEY_OVERLAY_WIDTH, 0),
            )
        }
        set(value) {
            val editor = prefs.edit()
            if (value == null) {
                editor.remove(KEY_OVERLAY_X).remove(KEY_OVERLAY_Y).remove(KEY_OVERLAY_WIDTH)
            } else {
                editor.putInt(KEY_OVERLAY_X, value.x)
                    .putInt(KEY_OVERLAY_Y, value.y)
                    .putInt(KEY_OVERLAY_WIDTH, value.width)
            }
            editor.apply()
        }

    // endregion

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    var autoCheckUpdates: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPDATES, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_UPDATES, value).apply()

    /** Version code of the last update a notification was shown for, to notify only once. */
    var lastNotifiedUpdate: Int
        get() = prefs.getInt(KEY_LAST_NOTIFIED_UPDATE, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_NOTIFIED_UPDATE, value).apply()

    var screenShareHintSeen: Boolean
        get() = prefs.getBoolean(KEY_SHARE_HINT_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_SHARE_HINT_SEEN, value).apply()

    /** Moves the single key/URL/model of version 0.1 into the per-provider layout. */
    private fun migrateLegacyProviderSettings() {
        val legacyKey = prefs.getString(LEGACY_API_KEY, null) ?: return
        val legacyUrl = prefs.getString(LEGACY_BASE_URL, null).orEmpty().trim().trimEnd('/')
        val legacyModel = prefs.getString(LEGACY_MODEL, null).orEmpty()
        val provider = ProviderCatalog.all.firstOrNull { it.baseUrl == legacyUrl }
            ?: if (legacyUrl.isBlank()) ProviderCatalog.OPENAI else ProviderCatalog.CUSTOM

        val editor = prefs.edit()
            .putString(KEY_PROVIDER, provider.id)
            .putString(keyFor(KEY_API_KEY_PREFIX, provider), legacyKey)
            .remove(LEGACY_API_KEY).remove(LEGACY_BASE_URL).remove(LEGACY_MODEL)
        if (legacyModel.isNotBlank()) editor.putString(keyFor(KEY_MODEL_PREFIX, provider), legacyModel)
        if (provider.isCustom) editor.putString(KEY_CUSTOM_BASE_URL, legacyUrl)
        if (legacyKey.isNotBlank()) editor.putBoolean(KEY_ONBOARDING_DONE, true)
        editor.apply()
    }

    private fun keyFor(prefix: String, provider: TranscriptionProvider) = prefix + provider.id

    companion object {
        const val DEFAULT_TEXT_SIZE_SP = 18f
        const val MIN_TEXT_SIZE_SP = 12f
        const val MAX_TEXT_SIZE_SP = 34f

        private const val PREFS_NAME = "live_subs_settings"
        private const val KEY_SOURCE = "source_language"
        private const val KEY_TARGET = "target_language"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_API_KEY_PREFIX = "api_key_"
        private const val KEY_MODEL_PREFIX = "model_"
        private const val KEY_CUSTOM_BASE_URL = "custom_base_url"
        private const val KEY_VERIFIED = "verified_provider"
        private const val KEY_SHOW_ORIGINAL = "show_original"
        private const val KEY_TEXT_SIZE = "subtitle_text_size"
        private const val KEY_THEME = "overlay_theme"
        private const val KEY_COMPACT = "compact_when_quiet"
        private const val KEY_SAVE_HISTORY = "save_history"
        private const val KEY_OVERLAY_X = "overlay_x"
        private const val KEY_OVERLAY_Y = "overlay_y"
        private const val KEY_OVERLAY_WIDTH = "overlay_width"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_SHARE_HINT_SEEN = "share_hint_seen"
        private const val KEY_AUTO_UPDATES = "auto_check_updates"
        private const val KEY_LAST_NOTIFIED_UPDATE = "last_notified_update"

        private const val LEGACY_API_KEY = "api_key"
        private const val LEGACY_BASE_URL = "api_base_url"
        private const val LEGACY_MODEL = "transcription_model"
    }
}

data class OverlayBounds(val x: Int, val y: Int, val width: Int)
