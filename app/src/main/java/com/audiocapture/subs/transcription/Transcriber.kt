package com.audiocapture.subs.transcription

import com.audiocapture.subs.language.Language

/** Converts a speech segment to text. Implementations may be cloud or on-device. */
interface Transcriber {
    /**
     * @param samples 16-bit mono PCM.
     * @return the recognized text, possibly empty when nothing intelligible was said.
     */
    suspend fun transcribe(samples: ShortArray, sampleRate: Int, language: Language): String
}

class TranscriptionException(message: String, cause: Throwable? = null) :
    Exception(message, cause)
