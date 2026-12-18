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
}
