package com.audiocapture.subs.language

import java.util.Locale

/**
 * A language the app can transcribe from or translate to.
 *
 * [code] is an ISO-639-1 code. It is shared by the transcription API (Whisper)
 * and the on-device translator (ML Kit), so adding a language is a one-line change
 * in [SupportedLanguages] as long as both engines support it.
 */
data class Language(val code: String) {
    fun displayName(locale: Locale = Locale.getDefault()): String =
        Locale.forLanguageTag(code).getDisplayLanguage(locale)
            .replaceFirstChar { it.titlecase(locale) }
}

object SupportedLanguages {
    val HEBREW = Language("he")
    val ENGLISH = Language("en")

    /** Languages offered in the UI. Order defines the order in the pickers. */
    val all: List<Language> = listOf(
        HEBREW,
        ENGLISH,
        Language("ar"),
        Language("ru"),
        Language("fr"),
        Language("es"),
        Language("de"),
    )

    fun fromCode(code: String?): Language? = all.firstOrNull { it.code == code }
}
