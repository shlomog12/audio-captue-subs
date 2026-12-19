package com.audiocapture.subs.translation

import com.audiocapture.subs.language.Language
import com.audiocapture.subs.language.SupportedLanguages
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AutoTranslatorTest {

    private class FakeDetector(private val result: String?) : LanguageDetector {
        override suspend fun detect(text: String): String? = result
        override fun close() = Unit
    }

    private class FakeTranslator(private val tag: String) : Translator {
        var prepared = 0
        override suspend fun prepare() { prepared++ }
        override suspend fun translate(text: String) = "$tag:$text"
        override fun close() = Unit
    }

    private fun translator(detected: String?, created: MutableList<Pair<String, String>> = mutableListOf()) =
        AutoTranslator(SupportedLanguages.ENGLISH, FakeDetector(detected)) { source, target ->
            created += source.code to target.code
            FakeTranslator("${source.code}>${target.code}")
        } to created

    @Test
    fun `translates from the detected language`() = runBlocking {
        val (auto, created) = translator("he")
        assertEquals("he>en:shalom", auto.translate("shalom"))
        assertEquals(listOf("he" to "en"), created)
    }

    @Test
    fun `reuses the translator for a language heard before`() = runBlocking {
        val (auto, created) = translator("fr")
        auto.translate("a")
        auto.translate("b")
        assertEquals(1, created.size)
    }

    @Test
    fun `text already in the target language is unchanged`() = runBlocking {
        val (auto, created) = translator("en")
        assertEquals("hello", auto.translate("hello"))
        assertEquals(0, created.size)
    }

    @Test
    fun `unknown or unsupported languages are left as they are`() = runBlocking {
        assertEquals("text", translator(null).first.translate("text"))
        assertEquals("text", translator("xx").first.translate("text"))
        assertEquals("text", translator(Language("auto").code).first.translate("text"))
    }

    @Test
    fun `blank text is returned without detection`() = runBlocking {
        assertEquals("  ", translator("he").first.translate("  "))
    }
}
