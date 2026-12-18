package com.audiocapture.subs.capture

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavEncoderTest {

    @Test
    fun `writes a valid PCM header followed by little-endian samples`() {
        val samples = shortArrayOf(1, -2, 300)
        val wav = WavEncoder.encode(samples, sampleRate = 16_000)
        val buffer = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)

        assertEquals(44 + samples.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals(wav.size - 8, buffer.getInt(4))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals(1, buffer.getShort(20).toInt()) // PCM
        assertEquals(1, buffer.getShort(22).toInt()) // mono
        assertEquals(16_000, buffer.getInt(24))
        assertEquals(32_000, buffer.getInt(28)) // byte rate
        assertEquals(16, buffer.getShort(34).toInt()) // bits per sample
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        assertEquals(samples.size * 2, buffer.getInt(40))
        assertEquals(1, buffer.getShort(44).toInt())
        assertEquals(-2, buffer.getShort(46).toInt())
        assertEquals(300, buffer.getShort(48).toInt())
    }
}
