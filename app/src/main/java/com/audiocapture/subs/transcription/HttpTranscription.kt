package com.audiocapture.subs.transcription

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Shared HTTP plumbing and error mapping for the REST transcribers. */
internal object HttpTranscription {

    val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    suspend fun <T> execute(
        client: OkHttpClient,
        request: Request,
        parse: (String) -> T,
    ): T = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = errorMessage(payload)
                    throw TranscriptionException(errorKind(response.code, message), message)
                }
                try {
                    parse(payload)
                } catch (e: JSONException) {
                    throw TranscriptionException(
                        ErrorKind.BAD_RESPONSE, "Unexpected response: ${payload.take(200)}", e,
                    )
                }
            }
        } catch (e: IOException) {
            throw TranscriptionException(ErrorKind.NETWORK, e.message ?: "Network error", e)
        }
    }

    fun errorKind(httpCode: Int, message: String): ErrorKind {
        val lower = message.lowercase()
        return when {
            httpCode == 401 || httpCode == 403 -> ErrorKind.INVALID_KEY
            "api key" in lower && ("invalid" in lower || "not valid" in lower) -> ErrorKind.INVALID_KEY
            httpCode == 402 || httpCode == 429 -> ErrorKind.QUOTA
            httpCode == 404 || "model" in lower && "not" in lower -> ErrorKind.MODEL_NOT_FOUND
            httpCode >= 500 -> ErrorKind.SERVER
            else -> ErrorKind.UNKNOWN
        }
    }

    /** Pulls a human-readable message out of the common error payload shapes. */
    fun errorMessage(payload: String): String {
        val json = try {
            JSONObject(payload)
        } catch (e: JSONException) {
            return payload.take(200)
        }
        // OpenAI / Groq / Gemini: {"error": {"message": "..."}}
        json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }?.let { return it }
        // ElevenLabs: {"detail": {"message": "..."}} or {"detail": "..."}
        json.optJSONObject("detail")?.optString("message")?.takeIf { it.isNotBlank() }?.let { return it }
        json.optString("detail").takeIf { it.isNotBlank() }?.let { return it }
        // Deepgram: {"err_msg": "..."}
        json.optString("err_msg").takeIf { it.isNotBlank() }?.let { return it }
        return payload.take(200)
    }
}
