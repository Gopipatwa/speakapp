package com.speakpractice.core.audio

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Sends the partner's voice to the loudspeaker, the earpiece (hold the phone to your ear, like a
 * real call) or a connected headset. During a practice call the audio mode is "communication",
 * the same mode phone and video calls use, so the earpiece can be chosen.
 */
@Singleton
class AudioRouter @Inject constructor(
    @ApplicationContext context: Context,
) {
    enum class Output { SPEAKER, EARPIECE, HEADSET }

    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val hasTelephonyEarpiece = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)

    private val _output = MutableStateFlow(Output.SPEAKER)
    val output: StateFlow<Output> = _output

    @Volatile var inCall: Boolean = false
        private set

    /** Attributes every voice player uses, so playback follows the chosen output. */
    fun attributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(if (inCall) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** The outputs this phone can offer right now. */
    fun available(): Set<Output> {
        val out = mutableSetOf(Output.SPEAKER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.availableCommunicationDevices.forEach { d -> outputOf(d.type)?.let(out::add) }
        } else {
            if (hasTelephonyEarpiece) out += Output.EARPIECE
            if (am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { outputOf(it.type) == Output.HEADSET }) out += Output.HEADSET
        }
        return out
    }

    /** Starts a practice call. A connected headset wins; otherwise [preferred]. */
    fun startCall(preferred: Output = Output.SPEAKER) {
        inCall = true
        runCatching { am.mode = AudioManager.MODE_IN_COMMUNICATION }
        val avail = available()
        setOutput(
            if (Output.HEADSET in avail) {
                Output.HEADSET
            } else if (preferred in avail) {
                preferred
            } else {
                Output.SPEAKER
            },
        )
    }

    fun setOutput(output: Output) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val device = am.availableCommunicationDevices.firstOrNull { outputOf(it.type) == output }
            if (device != null) runCatching { am.setCommunicationDevice(device) }
        } else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = output == Output.SPEAKER
        }
        _output.value = output
    }

    fun endCall() {
        if (!inCall) return
        inCall = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.clearCommunicationDevice() }
        } else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = false
        }
        runCatching { am.mode = AudioManager.MODE_NORMAL }
        _output.value = Output.SPEAKER
    }

    private fun outputOf(type: Int): Output? = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> Output.SPEAKER

        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> Output.EARPIECE

        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        -> Output.HEADSET

        else -> null
    }
}
