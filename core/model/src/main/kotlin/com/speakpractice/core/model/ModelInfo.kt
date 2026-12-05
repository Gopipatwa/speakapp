package com.speakpractice.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Contents of models.json: every downloadable model (chat, speech-to-text, VAD, voice). */
@Serializable
data class ModelCatalog(
    val models: List<ModelInfo>,
)

@Serializable
data class ModelInfo(
    val id: String,
    val kind: ModelKind,
    val engine: String,
    val displayName: String,
    val description: String = "",
    val sizeBytes: Long,
    val minRamGb: Int = 0,
    val speedTier: SpeedTier = SpeedTier.BALANCED,
    val files: List<ModelFile>,
    val licence: String,
    val licenceUrl: String,
    /** Gated on Hugging Face: needs the user's access token, or a manual import. */
    val requiresToken: Boolean = false,
    val recommended: Boolean = false,
    val voiceGender: VoiceGender? = null,
    /** For voices: the accent, e.g. "British English". */
    val accent: String? = null,
    /** For voices: a short recording to hear before downloading (needs internet). */
    val sampleUrl: String? = null,
)

@Serializable
data class ModelFile(
    val url: String,
    val fileName: String,
    val sha256: String? = null,
    val sizeBytes: Long = 0,
    /** A .tar.bz2 archive that is extracted after download. */
    val archive: Boolean = false,
)

@Serializable
enum class ModelKind {
    @SerialName("chat")
    CHAT,

    @SerialName("stt")
    STT,

    @SerialName("vad")
    VAD,

    @SerialName("tts")
    TTS,
}

@Serializable
enum class SpeedTier {
    @SerialName("fastest")
    FASTEST,

    @SerialName("balanced")
    BALANCED,

    @SerialName("best")
    BEST,
}
