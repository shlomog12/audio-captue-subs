package com.audiocapture.subs.transcription

import com.audiocapture.subs.capture.WavEncoder
import com.audiocapture.subs.language.Language
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Transcribes audio through an OpenAI-compatible `/audio/transcriptions` endpoint.
 *
 * Works with OpenAI (`whisper-1`, `gpt-4o-transcribe`, ...) and with compatible
 * providers such as Groq (`https://api.groq.com/openai/v1`, `whisper-large-v3`).
 */
class OpenAiTranscriber(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OkHttpClient = defaultClient(),
) : Transcriber {

    override suspend fun transcribe(
        samples: ShortArray,
        sampleRate: Int,
        language: Language,
    ): String = withContext(Dispatchers.IO) {
        val wav = WavEncoder.encode(samples, sampleRate)
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", model)
            .addFormDataPart("language", language.code)
            .addFormDataPart("response_format", "json")
            .addFormDataPart("file", "segment.wav", wav.toRequestBody(WAV_MEDIA_TYPE))
            .build()

        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/audio/transcriptions")
            .header("Authorization", "Bearer $apiKey")
            .post(body)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw TranscriptionException("HTTP ${response.code}: ${errorMessage(payload)}")
                }
                parseText(payload)
            }
        } catch (e: IOException) {
            throw TranscriptionException("Network error: ${e.message}", e)
        }
    }

    companion object {
        private val WAV_MEDIA_TYPE = "audio/wav".toMediaType()

        private fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        internal fun parseText(payload: String): String = try {
            JSONObject(payload).optString("text").trim()
        } catch (e: JSONException) {
            throw TranscriptionException("Unexpected response: ${payload.take(200)}", e)
        }

        internal fun errorMessage(payload: String): String = try {
            JSONObject(payload).optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: payload.take(200)
        } catch (e: JSONException) {
            payload.take(200)
        }
    }
}
