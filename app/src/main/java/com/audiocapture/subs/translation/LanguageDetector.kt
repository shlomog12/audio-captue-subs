package com.audiocapture.subs.translation

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import kotlinx.coroutines.tasks.await

/** Works out which language a piece of text is written in. */
interface LanguageDetector : AutoCloseable {
    /** An ISO-639-1 code, or null when the language cannot be determined. */
    suspend fun detect(text: String): String?
}

/** On-device detection with ML Kit; the model ships with the app. */
class MlKitLanguageDetector : LanguageDetector {

    private val client = LanguageIdentification.getClient(
        LanguageIdentificationOptions.Builder().setConfidenceThreshold(CONFIDENCE).build()
    )

    override suspend fun detect(text: String): String? {
        val code = client.identifyLanguage(text).await()
        return when (code) {
            UNDETERMINED -> null
            "iw" -> "he" // ML Kit may still report Hebrew with its legacy code
            else -> code
        }
    }

    override fun close() = client.close()

    private companion object {
        const val UNDETERMINED = "und"
        const val CONFIDENCE = 0.5f
    }
}
