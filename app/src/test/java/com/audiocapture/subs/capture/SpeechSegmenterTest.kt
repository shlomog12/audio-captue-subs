package com.audiocapture.subs.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpeechSegmenterTest {

    private val sampleRate = 1_000 // 1 sample per ms keeps the arithmetic readable
    private val frameMs = 100

    private fun silence() = ShortArray(frameMs)
    private fun speech() = ShortArray(frameMs) { if (it % 2 == 0) 3_000 else -3_000 }

    private fun segmenter() = SpeechSegmenter(
        sampleRate = sampleRate,
        silenceToCloseMs = 300,
        maxSegmentMs = 1_000,
        minSpeechMs = 200,
        preRollMs = 100,
    )

    @Test
    fun `silence alone produces no segment`() {
        val segmenter = segmenter()
        repeat(50) { assertNull(segmenter.accept(silence())) }
        assertNull(segmenter.flush())
    }

    @Test
    fun `speech followed by enough silence closes a segment including pre-roll`() {
        val segmenter = segmenter()
        segmenter.accept(silence())
        repeat(3) { assertNull(segmenter.accept(speech())) }
        assertNull(segmenter.accept(silence()))
        assertNull(segmenter.accept(silence()))
        val segment = segmenter.accept(silence())

        assertNotNull(segment)
        // 1 pre-roll frame + 3 speech frames + 3 silence frames
        assertEquals(7 * frameMs, segment!!.size)
    }

    @Test
    fun `long speech is split at the maximum segment length`() {
        val segmenter = segmenter()
        val segments = (1..25).mapNotNull { segmenter.accept(speech()) }

        assertEquals(2, segments.size)
        segments.forEach { assertEquals(1_000, it.size) }
    }

    @Test
    fun `short noise bursts are discarded`() {
        val segmenter = segmenter()
        segmenter.accept(speech())
        val results = (1..5).map { segmenter.accept(silence()) }
        results.forEach { assertNull(it) }
    }

    @Test
    fun `flush returns buffered speech`() {
        val segmenter = segmenter()
        repeat(4) { segmenter.accept(speech()) }
        assertEquals(4 * frameMs, segmenter.flush()!!.size)
        assertNull(segmenter.flush())
    }

    @Test
    fun `rms of a constant signal equals its amplitude`() {
        assertEquals(1_000.0, SpeechSegmenter.rms(ShortArray(10) { 1_000 }), 0.001)
        assertEquals(0.0, SpeechSegmenter.rms(ShortArray(0)), 0.0)
    }

    @Test
    fun `reset drops a segment in progress`() {
        val segmenter = segmenter()
        repeat(4) { segmenter.accept(speech()) }
        segmenter.reset()
        assertNull(segmenter.flush())
    }
}
