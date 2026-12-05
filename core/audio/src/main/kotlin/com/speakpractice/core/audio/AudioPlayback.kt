package com.speakpractice.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Plays generated PCM (from Piper) and pre-recorded asset files one at a time,
 * exposing the playback level so the orb can move with the voice.
 */
@Singleton
class AudioPlayback @Inject constructor(
    @ApplicationContext private val context: Context,
    private val router: AudioRouter,
) {
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level

    @Volatile private var track: AudioTrack? = null

    @Volatile private var player: MediaPlayer? = null

    /** Plays float PCM and suspends until finished. Cancelling stops playback. */
    suspend fun playPcm(samples: FloatArray, sampleRate: Int): Unit = withContext(Dispatchers.IO) {
        // A voice engine that could not speak a line returns no samples and a rate of 0;
        // AudioTrack would throw on that, so there is simply nothing to play.
        if (samples.isEmpty() || sampleRate <= 0) return@withContext
        val minBuffer = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        // Half a second of float audio, never below what the device needs.
        val bufferBytes = maxOf(minBuffer, sampleRate * Float.SIZE_BYTES / 2)
        val t = AudioTrack.Builder()
            .setAudioAttributes(speechAttributes())
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferBytes)
            .build()
        track = t
        try {
            t.play()
            val chunk = sampleRate / 20
            var i = 0
            while (i < samples.size) {
                ensureActive()
                val end = minOf(i + chunk, samples.size)
                val slice = samples.copyOfRange(i, end)
                _level.value = AudioLevel.normalized(slice)
                t.write(slice, 0, slice.size, AudioTrack.WRITE_BLOCKING)
                i = end
            }
        } finally {
            _level.value = 0f
            t.stop()
            t.release()
            track = null
        }
    }

    /** Plays an asset such as audio/female/cafe.greet.0.opus; suspends until done. */
    suspend fun playAsset(path: String, speed: Float = 1f): Unit = suspendCancellableCoroutine { cont ->
        val mp = MediaPlayer()
        player = mp
        try {
            context.assets.openFd(path).use { fd -> mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            mp.setAudioAttributes(speechAttributes())
            mp.prepare()
            mp.playbackParams = mp.playbackParams.setSpeed(speed)
            mp.setOnCompletionListener {
                it.release()
                player = null
                if (cont.isActive) cont.resume(Unit)
            }
            _level.value = 0.6f
            mp.start()
        } catch (e: Exception) {
            mp.release()
            player = null
            if (cont.isActive) cont.resume(Unit)
        }
        cont.invokeOnCancellation {
            runCatching {
                mp.stop()
                mp.release()
            }
            player = null
            _level.value = 0f
        }
    }.also { _level.value = 0f }

    /**
     * Streams a short recording from the internet, such as a voice sample before download.
     * Suspends until it ends; returns false when it could not be played (offline, bad link).
     */
    suspend fun playUrl(url: String): Boolean = suspendCancellableCoroutine { cont ->
        val mp = MediaPlayer()
        player = mp
        fun finish(ok: Boolean) {
            runCatching { mp.release() }
            if (player === mp) player = null
            _level.value = 0f
            if (cont.isActive) cont.resume(ok)
        }
        try {
            mp.setAudioAttributes(speechAttributes())
            mp.setDataSource(url)
            mp.setOnPreparedListener {
                _level.value = 0.6f
                it.start()
            }
            mp.setOnCompletionListener { finish(true) }
            mp.setOnErrorListener { _, _, _ ->
                finish(false)
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            finish(false)
        }
        cont.invokeOnCancellation {
            runCatching {
                mp.stop()
                mp.release()
            }
            if (player === mp) player = null
            _level.value = 0f
        }
    }

    fun assetExists(path: String): Boolean = runCatching { context.assets.openFd(path).close() }.isSuccess

    fun stop() {
        runCatching { track?.pause() }
        runCatching { player?.stop() }
        _level.value = 0f
    }

    /** Follows the call's chosen output (speaker, earpiece or headset). */
    private fun speechAttributes(): AudioAttributes = router.attributes()
}
