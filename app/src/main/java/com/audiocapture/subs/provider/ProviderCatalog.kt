package com.audiocapture.subs.provider

/** All transcription providers offered in the app, in display order. */
object ProviderCatalog {

    val GROQ = TranscriptionProvider(
        id = "groq",
        displayName = "Groq",
        brandColor = 0xFFF55036,
        api = ProviderApi.OPENAI_COMPATIBLE,
        baseUrl = "https://api.groq.com/openai/v1",
        models = listOf(
            ModelOption("whisper-large-v3", recommendedForHebrew = true),
            ModelOption("whisper-large-v3-turbo"),
        ),
        keyUrl = "https://console.groq.com/keys",
        pricingUrl = "https://groq.com/pricing",
        keyPrefixes = listOf("gsk_"),
        hasFreeTier = true,
    )

    val OPENAI = TranscriptionProvider(
        id = "openai",
        displayName = "OpenAI",
        brandColor = 0xFF10A37F,
        api = ProviderApi.OPENAI_COMPATIBLE,
        baseUrl = "https://api.openai.com/v1",
        models = listOf(
            ModelOption("gpt-4o-transcribe", recommendedForHebrew = true),
            ModelOption("gpt-transcribe"),
            ModelOption("gpt-4o-mini-transcribe"),
            ModelOption("whisper-1"),
        ),
        keyUrl = "https://platform.openai.com/api-keys",
        pricingUrl = "https://openai.com/api/pricing",
        keyPrefixes = listOf("sk-"),
        hasFreeTier = false,
    )

    val GEMINI = TranscriptionProvider(
        id = "gemini",
        displayName = "Google Gemini",
        brandColor = 0xFF4285F4,
        api = ProviderApi.GEMINI,
        baseUrl = "https://generativelanguage.googleapis.com/v1beta",
        models = listOf(
            ModelOption("gemini-flash-latest", recommendedForHebrew = true),
            ModelOption("gemini-flash-lite-latest"),
            ModelOption("gemini-2.5-flash"),
        ),
        keyUrl = "https://aistudio.google.com/apikey",
        pricingUrl = "https://ai.google.dev/gemini-api/docs/pricing",
        keyPrefixes = listOf("AIza", "AQ."),
        hasFreeTier = true,
    )

    val DEEPGRAM = TranscriptionProvider(
        id = "deepgram",
        displayName = "Deepgram",
        brandColor = 0xFF13EF93,
        api = ProviderApi.DEEPGRAM,
        baseUrl = "https://api.deepgram.com/v1",
        models = listOf(ModelOption("nova-3", recommendedForHebrew = true)),
        keyUrl = "https://console.deepgram.com",
        pricingUrl = "https://deepgram.com/pricing",
        keyPrefixes = emptyList(),
        hasFreeTier = true,
        streaming = true,
    )

    val ELEVENLABS = TranscriptionProvider(
        id = "elevenlabs",
        displayName = "ElevenLabs",
        brandColor = 0xFF8B5CF6,
        api = ProviderApi.ELEVENLABS,
        baseUrl = "https://api.elevenlabs.io/v1",
        models = listOf(
            ModelOption("scribe_v2", recommendedForHebrew = true),
            ModelOption("scribe_v3"),
        ),
        keyUrl = "https://elevenlabs.io/app/settings/api-keys",
        pricingUrl = "https://elevenlabs.io/pricing",
        keyPrefixes = listOf("sk_"),
        hasFreeTier = true,
    )

    val CUSTOM = TranscriptionProvider(
        id = "custom",
        displayName = "Custom",
        brandColor = 0xFF64748B,
        api = ProviderApi.OPENAI_COMPATIBLE,
        baseUrl = null,
        models = emptyList(),
        keyUrl = null,
        pricingUrl = null,
        keyPrefixes = emptyList(),
        hasFreeTier = false,
    )

    val DEFAULT = GROQ

    val all: List<TranscriptionProvider> = listOf(GROQ, OPENAI, GEMINI, DEEPGRAM, ELEVENLABS, CUSTOM)

    fun byId(id: String?): TranscriptionProvider? = all.firstOrNull { it.id == id }
}
