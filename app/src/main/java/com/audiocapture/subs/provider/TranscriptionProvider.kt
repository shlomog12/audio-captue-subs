package com.audiocapture.subs.provider

/** Wire protocol a provider speaks; each maps to one transcriber implementation. */
enum class ProviderApi { OPENAI_COMPATIBLE, GEMINI, DEEPGRAM, ELEVENLABS }

data class ModelOption(
    val id: String,
    val recommendedForHebrew: Boolean = false,
)

/**
 * A speech-to-text service the user can pick. Adding a provider means adding one
 * entry to [ProviderCatalog] (plus a transcriber if it speaks a new [ProviderApi]).
 */
data class TranscriptionProvider(
    val id: String,
    val displayName: String,
    /** ARGB color used for the provider's avatar. */
    val brandColor: Long,
    val api: ProviderApi,
    /** Fixed endpoint, or null when the user types it (custom provider). */
    val baseUrl: String?,
    val models: List<ModelOption>,
    val keyUrl: String?,
    val pricingUrl: String?,
    /** Known API key prefixes, used to warn about keys pasted into the wrong provider. Empty when unknown. */
    val keyPrefixes: List<String>,
    val hasFreeTier: Boolean,
    /** True when the provider streams results while speech is still in progress. */
    val streaming: Boolean = false,
) {
    val isCustom: Boolean get() = baseUrl == null

    val defaultModel: String
        get() = (models.firstOrNull { it.recommendedForHebrew } ?: models.firstOrNull())?.id.orEmpty()

    /** True when [key] clearly belongs to a different provider. */
    fun keyLooksWrong(key: String): Boolean {
        val trimmed = key.trim()
        if (trimmed.isEmpty() || keyPrefixes.isEmpty()) return false
        return keyPrefixes.none { trimmed.startsWith(it) }
    }
}
