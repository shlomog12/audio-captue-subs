package com.audiocapture.subs.translation

import com.audiocapture.subs.language.Language
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/**
 * On-device translation with Google ML Kit. Language models (~30 MB each) are
 * downloaded once and then work offline.
 */
class MlKitTranslator(source: Language, target: Language) : Translator {

    private val client = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(requireMlKitLanguage(source))
            .setTargetLanguage(requireMlKitLanguage(target))
            .build()
    )

    override suspend fun prepare() {
        client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
    }

    override suspend fun translate(text: String): String =
        if (text.isBlank()) text else client.translate(text).await()

    override fun close() = client.close()

    companion object {
        private fun requireMlKitLanguage(language: Language): String =
            requireNotNull(TranslateLanguage.fromLanguageTag(language.code)) {
                "ML Kit does not support language '${language.code}'"
            }

        fun create(source: Language, target: Language): Translator = when {
            source.isAuto -> AutoTranslator(target, MlKitLanguageDetector())
            source == target -> IdentityTranslator
            else -> MlKitTranslator(source, target)
        }
    }
}
