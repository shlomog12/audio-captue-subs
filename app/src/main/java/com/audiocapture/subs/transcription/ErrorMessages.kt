package com.audiocapture.subs.transcription

import android.content.Context
import com.audiocapture.subs.R

/** Plain-language text for transcription failures, shown in the app and the overlay. */
object ErrorMessages {
    fun describe(context: Context, error: TranscriptionException): String = when (error.kind) {
        ErrorKind.INVALID_KEY -> context.getString(R.string.error_invalid_key)
        ErrorKind.QUOTA -> context.getString(R.string.error_quota)
        ErrorKind.MODEL_NOT_FOUND -> context.getString(R.string.error_model_not_found)
        ErrorKind.NETWORK -> context.getString(R.string.error_network)
        ErrorKind.SERVER -> context.getString(R.string.error_server)
        ErrorKind.BAD_RESPONSE, ErrorKind.UNKNOWN ->
            context.getString(R.string.error_unknown, error.message.orEmpty().take(120))
    }
}
