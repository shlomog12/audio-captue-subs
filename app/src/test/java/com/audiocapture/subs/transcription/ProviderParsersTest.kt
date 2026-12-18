package com.audiocapture.subs.transcription

import com.audiocapture.subs.language.SupportedLanguages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderParsersTest {

    @Test
    fun `gemini joins all text parts of the first candidate`() {
        val payload = """{"candidates":[{"content":{"parts":[{"text":"shalom "},{"text":"olam"}]}}]}"""
        assertEquals("shalom olam", GeminiTranscriber.parseText(payload))
        assertEquals("", GeminiTranscriber.parseText("""{"candidates":[]}"""))
    }

    @Test
    fun `gemini request carries the prompt and inline wav audio`() {
        val body = GeminiTranscriber.buildRequestBody("prompt", "QUJD")
        val parts = body.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        assertEquals("prompt", parts.getJSONObject(0).getString("text"))
        val inline = parts.getJSONObject(1).getJSONObject("inline_data")
        assertEquals("audio/wav", inline.getString("mime_type"))
        assertEquals("QUJD", inline.getString("data"))
    }

    @Test
    fun `gemini prompt names the spoken language in English`() {
        assertTrue(GeminiTranscriber.prompt(SupportedLanguages.HEBREW).contains("Hebrew"))
    }

    @Test
    fun `deepgram batch transcript is read from the first alternative`() {
        val payload = """{"results":{"channels":[{"alternatives":[{"transcript":" ma nishma "}]}]}}"""
        assertEquals("ma nishma", DeepgramTranscriber.parseText(payload))
        assertEquals("", DeepgramTranscriber.parseText("{}"))
    }

    @Test
    fun `elevenlabs text field is returned`() {
        assertEquals("boker tov", ElevenLabsTranscriber.parseText("""{"language_code":"heb","text":"boker tov"}"""))
    }

    @Test
    fun `deepgram streaming results carry the final flag`() {
        val interim = """{"type":"Results","is_final":false,"channel":{"alternatives":[{"transcript":"hel"}]}}"""
        val final = """{"type":"Results","is_final":true,"channel":{"alternatives":[{"transcript":"hello"}]}}"""
        assertEquals(StreamingResult("hel", isFinal = false), DeepgramStreamingTranscriber.parseResult(interim))
        assertEquals(StreamingResult("hello", isFinal = true), DeepgramStreamingTranscriber.parseResult(final))
    }

    @Test
    fun `deepgram streaming ignores metadata and empty transcripts`() {
        assertNull(DeepgramStreamingTranscriber.parseResult("""{"type":"Metadata"}"""))
        assertNull(
            DeepgramStreamingTranscriber.parseResult(
                """{"type":"Results","is_final":true,"channel":{"alternatives":[{"transcript":""}]}}"""
            )
        )
        assertNull(DeepgramStreamingTranscriber.parseResult("garbage"))
    }
}
