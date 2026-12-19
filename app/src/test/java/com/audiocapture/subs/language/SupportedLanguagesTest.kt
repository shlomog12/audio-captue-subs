package com.audiocapture.subs.language

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportedLanguagesTest {

    @Test
    fun `codes are unique two-letter ISO codes`() {
        val codes = SupportedLanguages.all.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
        assertTrue(codes.all { it.length == 2 && it == it.lowercase() })
    }

    @Test
    fun `hebrew and english come first`() {
        assertEquals(listOf("he", "en"), SupportedLanguages.all.take(2).map { it.code })
    }

    @Test
    fun `lookup by code finds a language`() {
        assertNotNull(SupportedLanguages.fromCode("ja"))
        assertEquals(null, SupportedLanguages.fromCode("xx"))
    }
}
