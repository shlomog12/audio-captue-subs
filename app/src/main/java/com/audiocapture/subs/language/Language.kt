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
    /** True for the "detect the spoken language" pseudo-language. */
    val isAuto: Boolean get() = code == SupportedLanguages.AUTO_CODE

    fun displayName(locale: Locale = Locale.getDefault()): String =
        Locale.forLanguageTag(code).getDisplayLanguage(locale)
            .replaceFirstChar { it.titlecase(locale) }
}

object SupportedLanguages {
    const val AUTO_CODE = "auto"

    /** Only valid as a spoken (source) language: the transcription service works it out. */
    val AUTO = Language(AUTO_CODE)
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
        Language("pt"),
        Language("it"),
        Language("tr"),
        Language("uk"),
        Language("pl"),
        Language("nl"),
        Language("fa"),
        Language("hi"),
        Language("zh"),
        Language("ja"),
        Language("ko"),
        Language("el"),
        Language("ro"),
        Language("hu"),
        Language("cs"),
        Language("sv"),
        Language("vi"),
        Language("id"),
        Language("th"),
    )

    /** Languages offered for the spoken side: auto-detect first, then every supported language. */
    val sources: List<Language> = listOf(AUTO) + all

    fun fromCode(code: String?): Language? = sources.firstOrNull { it.code == code }
}
