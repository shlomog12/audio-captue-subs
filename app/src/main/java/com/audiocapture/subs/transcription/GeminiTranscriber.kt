package com.audiocapture.subs.transcription

import android.util.Base64
import com.audiocapture.subs.capture.WavEncoder
import com.audiocapture.subs.language.Language
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Transcribes with Google Gemini's `generateContent`, sending the audio inline. */
class GeminiTranscriber(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OkHttpClient = HttpTranscription.defaultClient,
) : Transcriber {

    override suspend fun transcribe(samples: ShortArray, sampleRate: Int, language: Language): String {
        val audio = Base64.encodeToString(WavEncoder.encode(samples, sampleRate), Base64.NO_WRAP)
        val body = buildRequestBody(prompt(language), audio).toString()
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/models/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        return HttpTranscription.execute(client, request, ::parseText)
    }

    companion object {
        internal fun prompt(language: Language): String {
            val spoken = if (language.isAuto) {
                "in the language that is spoken"
            } else {
                "in " + Locale.forLanguageTag(language.code).getDisplayLanguage(Locale.ENGLISH)
            }
            return "Transcribe the speech in this audio verbatim, $spoken. " +
                "Reply with the transcript only: no translation, labels, timestamps or commentary. " +
                "If there is no intelligible speech, reply with nothing."
        }

        internal fun buildRequestBody(prompt: String, base64Audio: String): JSONObject {
            val parts = JSONArray()
                .put(JSONObject().put("text", prompt))
                .put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject().put("mime_type", "audio/wav").put("data", base64Audio),
                    )
                )
            return JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                .put("generationConfig", JSONObject().put("temperature", 0))
        }

        internal fun parseText(payload: String): String {
            val candidates = JSONObject(payload).optJSONArray("candidates") ?: return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return ""
            return buildString {
                for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text").orEmpty())
            }.trim()
        }
    }
}
