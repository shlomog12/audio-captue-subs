package com.audiocapture.subs.transcription

import com.audiocapture.subs.language.Language
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONException
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Real-time transcription over Deepgram's streaming WebSocket. Interim results arrive
 * while the speaker is still talking, which cuts subtitle latency well below a second.
 */
class DeepgramStreamingTranscriber(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OkHttpClient = HttpTranscription.defaultClient,
) : StreamingTranscriber {

    override fun open(language: Language, sampleRate: Int): StreamingSession {
        val httpUrl = "${baseUrl.trimEnd('/')}/listen".toHttpUrl().newBuilder()
            .addQueryParameter("model", model)
            .addQueryParameter("language", if (language.isAuto) "multi" else language.code)
            .addQueryParameter("encoding", "linear16")
            .addQueryParameter("sample_rate", sampleRate.toString())
            .addQueryParameter("channels", "1")
            .addQueryParameter("interim_results", "true")
            .addQueryParameter("smart_format", "true")
            .addQueryParameter("endpointing", "300")
            .build()
        val request = Request.Builder()
            .url(httpUrl.toString().replaceFirst("https://", "wss://"))
            .header("Authorization", "Token $apiKey")
            .build()
        return Session(client, request)
    }

    private class Session(client: OkHttpClient, request: Request) : StreamingSession {
        private val channel = Channel<StreamingResult>(Channel.UNLIMITED)
        private val socket: WebSocket = client.newWebSocket(request, Listener())

        override val results: Flow<StreamingResult> = channel.receiveAsFlow()

        override fun sendAudio(frame: ShortArray) {
            val buffer = ByteBuffer.allocate(frame.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            frame.forEach { buffer.putShort(it) }
            socket.send(buffer.array().toByteString())
        }

        override fun keepAlive() {
            socket.send(KEEP_ALIVE)
        }

        override fun close() {
            socket.send(CLOSE_STREAM)
            socket.close(NORMAL_CLOSURE, null)
            channel.close()
        }

        private inner class Listener : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                parseResult(text)?.let { channel.trySend(it) }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = Unit

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                channel.close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val error = if (response != null) {
                    val message = HttpTranscription.errorMessage(response.body?.string().orEmpty())
                    TranscriptionException(
                        HttpTranscription.errorKind(response.code, message), message, t,
                    )
                } else {
                    TranscriptionException(ErrorKind.NETWORK, t.message ?: "Connection lost", t)
                }
                channel.close(error)
            }
        }
    }

    companion object {
        private const val KEEP_ALIVE = """{"type":"KeepAlive"}"""
        private const val CLOSE_STREAM = """{"type":"CloseStream"}"""
        private const val NORMAL_CLOSURE = 1000

        /** Returns the transcript carried by a `Results` message, or null for other messages. */
        internal fun parseResult(message: String): StreamingResult? {
            val json = try {
                JSONObject(message)
            } catch (e: JSONException) {
                return null
            }
            if (json.optString("type") != "Results") return null
            val transcript = json.optJSONObject("channel")
                ?.optJSONArray("alternatives")?.optJSONObject(0)
                ?.optString("transcript").orEmpty().trim()
            if (transcript.isEmpty()) return null
            return StreamingResult(transcript, isFinal = json.optBoolean("is_final"))
        }
    }
}
