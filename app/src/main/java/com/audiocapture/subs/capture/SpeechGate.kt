package com.audiocapture.subs.capture

/**
 * Decides which frames are worth streaming. Quiet stretches are not sent (streaming
 * providers bill by audio sent); a short pre-roll and hangover keep word edges intact.
 */
class SpeechGate(
    private val sampleRate: Int,
    private val speechThreshold: Double = SpeechSegmenter.DEFAULT_SPEECH_THRESHOLD,
    hangoverMs: Int = 1_200,
    private val preRollMs: Int = 300,
) {
    private val hangoverSamples = sampleRate.toLong() * hangoverMs / 1000
    private val preRoll = ArrayDeque<ShortArray>()
    private var preRollSamples = 0
    private var hangoverRemaining = 0L

    /** Returns the frames to send now (possibly including buffered pre-roll), or none. */
    fun accept(frame: ShortArray): List<ShortArray> {
        if (SpeechSegmenter.rms(frame) >= speechThreshold) {
            val out = ArrayList<ShortArray>(preRoll.size + 1)
            out.addAll(preRoll)
            out.add(frame)
            preRoll.clear()
            preRollSamples = 0
            hangoverRemaining = hangoverSamples
            return out
        }
        if (hangoverRemaining > 0) {
            hangoverRemaining -= frame.size
            return listOf(frame)
        }
        preRoll.addLast(frame)
        preRollSamples += frame.size
        val maxPreRoll = sampleRate.toLong() * preRollMs / 1000
        while (preRoll.size > 1 && preRollSamples - preRoll.first().size >= maxPreRoll) {
            preRollSamples -= preRoll.removeFirst().size
        }
        return emptyList()
    }

    fun reset() {
        preRoll.clear()
        preRollSamples = 0
        hangoverRemaining = 0
    }
}
