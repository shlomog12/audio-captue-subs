package com.audiocapture.subs.translation

import com.audiocapture.subs.language.Language
import com.audiocapture.subs.language.SupportedLanguages

/**
 * Translates text whose language is not known in advance: each piece is identified first,
 * then handed to a translator for that language pair. Text that is already in the target
 * language, or whose language is unknown or unsupported, is returned unchanged.
 */
class AutoTranslator(
    private val target: Language,
    private val detector: LanguageDetector,
    private val createTranslator: (Language, Language) -> Translator = MlKitTranslator.Companion::create,
) : Translator {

    private val translators = mutableMapOf<String, Translator>()

    // Language models are downloaded the first time a language is heard.
    override suspend fun prepare() = Unit

    override suspend fun translate(text: String): String {
        if (text.isBlank()) return text
        val source = detector.detect(text)?.let(SupportedLanguages::fromCode) ?: return text
        if (source.isAuto || source == target) return text
        val translator = translators.getOrPut(source.code) { createTranslator(source, target) }
        translator.prepare()
        return translator.translate(text)
    }

    override fun close() {
        translators.values.forEach { it.close() }
        translators.clear()
        detector.close()
    }
}
