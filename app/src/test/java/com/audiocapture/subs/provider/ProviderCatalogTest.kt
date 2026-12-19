package com.audiocapture.subs.provider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderCatalogTest {

    @Test
    fun `ids are unique and resolvable`() {
        val ids = ProviderCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        ProviderCatalog.all.forEach { assertEquals(it, ProviderCatalog.byId(it.id)) }
        assertNull(ProviderCatalog.byId("missing"))
    }

    @Test
    fun `every built-in provider has a default model and a key page`() {
        ProviderCatalog.all.filterNot { it.isCustom }.forEach {
            assertTrue(it.id, it.defaultModel.isNotBlank())
            assertTrue(it.id, it.keyUrl!!.startsWith("https://"))
        }
    }

    @Test
    fun `default model prefers the one recommended for Hebrew`() {
        assertEquals("whisper-large-v3", ProviderCatalog.GROQ.defaultModel)
    }

    @Test
    fun `key prefix check flags keys of other providers`() {
        assertTrue(ProviderCatalog.GROQ.keyLooksWrong("sk-proj-123"))
        assertFalse(ProviderCatalog.GROQ.keyLooksWrong("gsk_abc"))
        assertFalse(ProviderCatalog.GROQ.keyLooksWrong(""))
        assertFalse(ProviderCatalog.DEEPGRAM.keyLooksWrong("anything"))
        assertFalse(ProviderCatalog.GEMINI.keyLooksWrong("AIzaSyAbc"))
        assertFalse(ProviderCatalog.GEMINI.keyLooksWrong("AQ.Ab8Abc"))
        assertTrue(ProviderCatalog.GEMINI.keyLooksWrong("gsk_abc"))
    }
}
