package com.audiocapture.subs.translation

/** Translates text between a fixed pair of languages. */
interface Translator : AutoCloseable {
    /** Prepares the translator (e.g. downloads a language model). Safe to call repeatedly. */
    suspend fun prepare()

    suspend fun translate(text: String): String
}

/** Used when source and target languages are the same. */
object IdentityTranslator : Translator {
    override suspend fun prepare() = Unit
    override suspend fun translate(text: String): String = text
    override fun close() = Unit
}
