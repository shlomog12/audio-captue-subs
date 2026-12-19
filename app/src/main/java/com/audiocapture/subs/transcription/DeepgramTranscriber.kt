package com.audiocapture.subs.transcription

import com.audiocapture.subs.capture.WavEncoder
import com.audiocapture.subs.language.Language
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** Deepgram pre-recorded (batch) transcription, used for segments and connection tests. */
class DeepgramTranscriber(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OkHttpClient = HttpTranscription.defaultClient,
) : Transcriber {

    override suspend fun transcribe(samples: ShortArray, sampleRate: Int, language: Language): String {
        val url = "${baseUrl.trimEnd('/')}/listen".toHttpUrl().newBuilder()
            .addQueryParameter("model", model)
            .apply {
                if (language.isAuto) addQueryParameter("detect_language", "true")
                else addQueryParameter("language", language.code)
            }
            .addQueryParameter("smart_format", "true")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Token $apiKey")
            .post(WavEncoder.encode(samples, sampleRate).toRequestBody("audio/wav".toMediaType()))
            .build()
        return HttpTranscription.execute(client, request, ::parseText)
    }

    companion object {
        internal fun parseText(payload: String): String =
            JSONObject(payload).optJSONObject("results")
                ?.optJSONArray("channels")?.optJSONObject(0)
                ?.optJSONArray("alternatives")?.optJSONObject(0)
                ?.optString("transcript").orEmpty().trim()
    }
}
