package com.speakpractice.core.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import javax.inject.Inject
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

/** Captures 16 kHz mono audio as float frames of [FRAME_SIZE] samples while collected. */
class MicrophoneSource @Inject constructor() {

    @SuppressLint("MissingPermission") // Callers check RECORD_AUDIO through core:permissions first.
    fun frames(): Flow<FloatArray> = flow {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer, FRAME_SIZE * 4),
        )
        check(record.state == AudioRecord.STATE_INITIALIZED) { "Microphone unavailable" }
        val shorts = ShortArray(FRAME_SIZE)
        try {
            record.startRecording()
            while (coroutineContext.isActive) {
                val read = record.read(shorts, 0, FRAME_SIZE)
                if (read <= 0) continue
                emit(FloatArray(read) { shorts[it] / 32768f })
            }
        } finally {
            record.stop()
            record.release()
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        const val SAMPLE_RATE = 16_000

        /** 32 ms, the window size Silero VAD expects. */
        const val FRAME_SIZE = 512
    }
}
