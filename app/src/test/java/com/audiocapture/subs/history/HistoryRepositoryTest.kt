package com.audiocapture.subs.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryRepositoryTest {

    @Test
    fun `entries survive an encode-decode round trip`() {
        val entry = HistoryEntry(1_700_000_000_000, 1_699_999_000_000, "שלום\nעולם", "Hello \"world\"")
        assertEquals(entry, HistoryRepository.decode(HistoryRepository.encode(entry)))
    }

    @Test
    fun `corrupt lines are skipped`() {
        assertNull(HistoryRepository.decode("{not json"))
    }
}
