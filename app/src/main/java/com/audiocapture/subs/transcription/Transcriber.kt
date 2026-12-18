package com.audiocapture.subs.transcription

import com.audiocapture.subs.language.Language
import kotlinx.coroutines.flow.Flow

/** Converts a finished speech segment to text. */
interface Transcriber {
    /**
     * @param samples 16-bit mono PCM.
     * @return the recognized text, possibly empty when nothing intelligible was said.
     */
    suspend fun transcribe(samples: ShortArray, sampleRate: Int, language: Language): String
}

/** A live transcription session fed with audio frames as they are captured. */
interface StreamingSession : AutoCloseable {
    /** Interim and final results, in order. Completes when the session ends. */
    val results: Flow<StreamingResult>

    fun sendAudio(frame: ShortArray)

    /** Keeps the connection open while no audio is being sent. */
    fun keepAlive()
}

data class StreamingResult(val text: String, val isFinal: Boolean)

/** Providers that can transcribe while speech is still in progress. */
interface StreamingTranscriber {
    fun open(language: Language, sampleRate: Int): StreamingSession
}

enum class ErrorKind { INVALID_KEY, QUOTA, MODEL_NOT_FOUND, NETWORK, SERVER, BAD_RESPONSE, UNKNOWN }

class TranscriptionException(
    val kind: ErrorKind,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
