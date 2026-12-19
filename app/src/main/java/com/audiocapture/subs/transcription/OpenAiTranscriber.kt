package com.audiocapture.subs.transcription

import com.audiocapture.subs.capture.WavEncoder
import com.audiocapture.subs.language.Language
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Transcribes through an OpenAI-compatible `/audio/transcriptions` endpoint
 * (OpenAI, Groq, and self-hosted Whisper servers).
 */
class OpenAiTranscriber(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OkHttpClient = HttpTranscription.defaultClient,
) : Transcriber {

    override suspend fun transcribe(samples: ShortArray, sampleRate: Int, language: Language): String {
        val wav = WavEncoder.encode(samples, sampleRate)
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", model)
            .apply { if (!language.isAuto) addFormDataPart("language", language.code) }
            .addFormDataPart("response_format", "json")
            .addFormDataPart("file", "segment.wav", wav.toRequestBody("audio/wav".toMediaType()))
            .build()
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/audio/transcriptions")
            .header("Authorization", "Bearer $apiKey")
            .post(body)
            .build()
        return HttpTranscription.execute(client, request, ::parseText)
    }

    companion object {
        internal fun parseText(payload: String): String = JSONObject(payload).optString("text").trim()
    }
}
