package com.audiocapture.subs.transcription

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenAiTranscriberTest {

    @Test
    fun `parses and trims the text field`() {
        assertEquals("shalom", OpenAiTranscriber.parseText("""{"text": "  shalom "}"""))
    }

    @Test
    fun `missing text yields an empty string`() {
        assertEquals("", OpenAiTranscriber.parseText("{}"))
    }

    @Test(expected = TranscriptionException::class)
    fun `malformed json is reported as a transcription error`() {
        OpenAiTranscriber.parseText("not json")
    }

    @Test
    fun `extracts the API error message when present`() {
        val payload = """{"error": {"message": "Invalid API key"}}"""
        assertEquals("Invalid API key", OpenAiTranscriber.errorMessage(payload))
        assertEquals("oops", OpenAiTranscriber.errorMessage("oops"))
    }
}
