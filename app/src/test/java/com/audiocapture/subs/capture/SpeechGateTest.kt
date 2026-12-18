package com.audiocapture.subs.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechGateTest {

    private val frameMs = 100
    private fun silence() = ShortArray(frameMs)
    private fun speech() = ShortArray(frameMs) { if (it % 2 == 0) 3_000 else -3_000 }
    private fun gate() = SpeechGate(sampleRate = 1_000, hangoverMs = 200, preRollMs = 200)

    @Test
    fun `silence is held back`() {
        val gate = gate()
        repeat(10) { assertTrue(gate.accept(silence()).isEmpty()) }
    }

    @Test
    fun `speech releases the pre-roll, then a short hangover follows`() {
        val gate = gate()
        repeat(5) { gate.accept(silence()) }
        assertEquals(3, gate.accept(speech()).size) // 2 pre-roll frames + the speech frame
        assertEquals(1, gate.accept(silence()).size)
        assertEquals(1, gate.accept(silence()).size)
        assertTrue(gate.accept(silence()).isEmpty())
    }

    @Test
    fun `reset forgets buffered audio`() {
        val gate = gate()
        repeat(3) { gate.accept(silence()) }
        gate.reset()
        assertEquals(1, gate.accept(speech()).size)
    }
}
