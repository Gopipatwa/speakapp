package com.speakpractice.core.audio

import kotlin.math.log10
import kotlin.math.sqrt

object AudioLevel {
    /** Root-mean-square of a frame. */
    fun rms(frame: FloatArray): Float {
        if (frame.isEmpty()) return 0f
        var sum = 0.0
        for (s in frame) sum += s * s
        return sqrt(sum / frame.size).toFloat()
    }

    /** Maps RMS to 0..1 on a decibel scale, good for driving the orb. */
    fun normalized(frame: FloatArray): Float {
        val r = rms(frame)
        if (r <= 1e-5f) return 0f
        val db = 20 * log10(r)
        return ((db + 50f) / 40f).coerceIn(0f, 1f)
    }
}
