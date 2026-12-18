package com.audiocapture.subs.transcription

import com.audiocapture.subs.capture.AudioCaptureService
import com.audiocapture.subs.language.Language
import com.audiocapture.subs.provider.ProviderApi
import com.audiocapture.subs.provider.TranscriptionProvider

/** Everything needed to talk to one provider. */
data class ProviderConfig(
    val provider: TranscriptionProvider,
    val apiKey: String,
    val model: String,
    /** Endpoint actually used: the provider's own, or the user's for a custom provider. */
    val baseUrl: String,
)

object TranscriberFactory {

    fun create(config: ProviderConfig): Transcriber = with(config) {
        when (provider.api) {
            ProviderApi.OPENAI_COMPATIBLE -> OpenAiTranscriber(baseUrl, apiKey, model)
            ProviderApi.GEMINI -> GeminiTranscriber(baseUrl, apiKey, model)
            ProviderApi.DEEPGRAM -> DeepgramTranscriber(baseUrl, apiKey, model)
            ProviderApi.ELEVENLABS -> ElevenLabsTranscriber(baseUrl, apiKey, model)
        }
    }

    /** A streaming transcriber when the provider supports one, otherwise null. */
    fun createStreaming(config: ProviderConfig): StreamingTranscriber? = with(config) {
        if (provider.streaming && provider.api == ProviderApi.DEEPGRAM) {
            DeepgramStreamingTranscriber(baseUrl, apiKey, model)
        } else {
            null
        }
    }

    /**
     * Verifies key, model and endpoint by transcribing a short silent clip.
     * Throws [TranscriptionException] describing what is wrong.
     */
    suspend fun testConnection(config: ProviderConfig, language: Language) {
        val sampleRate = AudioCaptureService.SAMPLE_RATE
        create(config).transcribe(ShortArray(sampleRate * 6 / 10), sampleRate, language)
    }
}
