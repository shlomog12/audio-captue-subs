package com.audiocapture.subs.capture

import kotlin.math.sqrt

/**
 * Splits a continuous PCM stream into speech segments using a simple energy-based
 * voice activity detector.
 *
 * A segment starts when a frame's RMS energy exceeds [speechThreshold] and ends after
 * [silenceToCloseMs] of consecutive quiet frames, or when it reaches [maxSegmentMs].
 * Segments with less than [minSpeechMs] of speech are dropped, which avoids sending
 * clicks and background noise to the transcription service.
 *
 * Not thread-safe: feed it from a single capture loop.
 */
class SpeechSegmenter(
    private val sampleRate: Int,
    private val speechThreshold: Double = DEFAULT_SPEECH_THRESHOLD,
    private val silenceToCloseMs: Int = 700,
    private val maxSegmentMs: Int = 8_000,
    private val minSpeechMs: Int = 300,
    private val preRollMs: Int = 200,
) {
    private val buffer = ShortArrayBuilder()
    private val preRoll = ArrayDeque<ShortArray>()
    private var preRollSamples = 0
    private var inSpeech = false
    private var speechSamples = 0
    private var trailingSilenceSamples = 0

    /**
     * Feeds one frame of 16-bit mono PCM. Returns a finished segment when this frame
     * closes one, otherwise null.
     */
    fun accept(frame: ShortArray): ShortArray? {
        val loud = rms(frame) >= speechThreshold

        if (!inSpeech) {
            if (!loud) {
                rememberPreRoll(frame)
                return null
            }
            inSpeech = true
            preRoll.forEach { buffer.append(it) }
            clearPreRoll()
        }

        buffer.append(frame)
        if (loud) {
            speechSamples += frame.size
            trailingSilenceSamples = 0
        } else {
            trailingSilenceSamples += frame.size
        }

        val closedBySilence = trailingSilenceSamples >= msToSamples(silenceToCloseMs)
        val closedByLength = buffer.size >= msToSamples(maxSegmentMs)
        return if (closedBySilence || closedByLength) finishSegment() else null
    }

    /** Drops any buffered audio, e.g. while capture is paused. */
    fun reset() {
        buffer.clear()
        clearPreRoll()
        inSpeech = false
        speechSamples = 0
        trailingSilenceSamples = 0
    }

    /** Returns whatever speech is buffered (e.g. when capture stops), or null. */
    fun flush(): ShortArray? = if (inSpeech) finishSegment() else null

    private fun finishSegment(): ShortArray? {
        val hasEnoughSpeech = speechSamples >= msToSamples(minSpeechMs)
        val segment = if (hasEnoughSpeech) buffer.toArray() else null
        buffer.clear()
        inSpeech = false
        speechSamples = 0
        trailingSilenceSamples = 0
        return segment
    }

    private fun rememberPreRoll(frame: ShortArray) {
        preRoll.addLast(frame)
        preRollSamples += frame.size
        while (preRollSamples - preRoll.first().size >= msToSamples(preRollMs)) {
            preRollSamples -= preRoll.removeFirst().size
        }
    }

    private fun clearPreRoll() {
        preRoll.clear()
        preRollSamples = 0
    }

    private fun msToSamples(ms: Int): Int = (sampleRate.toLong() * ms / 1000).toInt()

    companion object {
        /** RMS level (out of 32767) treated as speech. Tuned for typical media volume. */
        const val DEFAULT_SPEECH_THRESHOLD = 400.0

        fun rms(frame: ShortArray): Double {
            if (frame.isEmpty()) return 0.0
            var sum = 0.0
            for (sample in frame) {
                sum += sample.toDouble() * sample
            }
            return sqrt(sum / frame.size)
        }
    }
}

/** Growable ShortArray, avoiding boxing that a MutableList<Short> would cause. */
internal class ShortArrayBuilder(initialCapacity: Int = 16_000) {
    private var data = ShortArray(initialCapacity)
    var size = 0
        private set

    fun append(chunk: ShortArray) {
        if (size + chunk.size > data.size) {
            data = data.copyOf(maxOf(data.size * 2, size + chunk.size))
        }
        chunk.copyInto(data, destinationOffset = size)
        size += chunk.size
    }

    fun toArray(): ShortArray = data.copyOf(size)

    fun clear() {
        size = 0
    }
}
