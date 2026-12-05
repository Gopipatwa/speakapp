package com.speakpractice.core.tts

import com.speakpractice.core.audio.AudioPlayback
import com.speakpractice.core.model.VoiceGender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Plays the recorded file for a scripted line (natural voice, no wait).
 * Lines without a recording yet are spoken by [fallback].
 */
class PrerecordedVoicePlayer(
    private val playback: AudioPlayback,
    private val gender: VoiceGender,
    private val fallback: VoicePlayer,
) : VoicePlayer {
    override val level: StateFlow<Float> = combine(playback.level, fallback.level) { a, b -> maxOf(a, b) }
        .stateIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.Eagerly, 0f)

    override suspend fun speak(text: String, audioId: String?, rate: Float) {
        val path = audioId?.let { "audio/${gender.name.lowercase()}/$it.opus" }
        if (path != null && playback.assetExists(path)) {
            playback.playAsset(path, rate)
        } else {
            fallback.speak(text, audioId, rate)
        }
    }

    override fun stop() {
        playback.stop()
        fallback.stop()
    }
}
