package com.audiocapture.subs.transcription

import org.junit.Assert.assertEquals
import org.junit.Test

class HttpTranscriptionTest {

    @Test
    fun `extracts messages from each provider's error format`() {
        assertEquals("Invalid API key", HttpTranscription.errorMessage("""{"error": {"message": "Invalid API key"}}"""))
        assertEquals("bad key", HttpTranscription.errorMessage("""{"detail": {"status": "x", "message": "bad key"}}"""))
        assertEquals("plain detail", HttpTranscription.errorMessage("""{"detail": "plain detail"}"""))
        assertEquals("dg error", HttpTranscription.errorMessage("""{"err_code": "X", "err_msg": "dg error"}"""))
        assertEquals("not json", HttpTranscription.errorMessage("not json"))
    }

    @Test
    fun `maps status codes and messages to error kinds`() {
        assertEquals(ErrorKind.INVALID_KEY, HttpTranscription.errorKind(401, ""))
        assertEquals(ErrorKind.INVALID_KEY, HttpTranscription.errorKind(403, ""))
        assertEquals(ErrorKind.INVALID_KEY, HttpTranscription.errorKind(400, "API key not valid. Please pass a valid API key."))
        assertEquals(ErrorKind.QUOTA, HttpTranscription.errorKind(429, "rate limited"))
        assertEquals(ErrorKind.MODEL_NOT_FOUND, HttpTranscription.errorKind(404, ""))
        assertEquals(ErrorKind.MODEL_NOT_FOUND, HttpTranscription.errorKind(400, "The model `x` does not exist"))
        assertEquals(ErrorKind.SERVER, HttpTranscription.errorKind(503, "overloaded"))
        assertEquals(ErrorKind.UNKNOWN, HttpTranscription.errorKind(400, "bad request"))
    }
}
