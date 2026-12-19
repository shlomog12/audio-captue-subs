package com.audiocapture.subs.transcription

import com.audiocapture.subs.capture.WavEncoder
import com.audiocapture.subs.language.Language
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** ElevenLabs Scribe speech-to-text. */
class ElevenLabsTranscriber(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OkHttpClient = HttpTranscription.defaultClient,
) : Transcriber {

    override suspend fun transcribe(samples: ShortArray, sampleRate: Int, language: Language): String {
        val wav = WavEncoder.encode(samples, sampleRate)
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model_id", model)
            .apply { if (!language.isAuto) addFormDataPart("language_code", language.code) }
            .addFormDataPart("tag_audio_events", "false")
            .addFormDataPart("file", "segment.wav", wav.toRequestBody("audio/wav".toMediaType()))
            .build()
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/speech-to-text")
            .header("xi-api-key", apiKey)
            .post(body)
            .build()
        return HttpTranscription.execute(client, request, ::parseText)
    }

    companion object {
        internal fun parseText(payload: String): String = JSONObject(payload).optString("text").trim()
    }
}
