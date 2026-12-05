package com.speakpractice.data.models

import com.speakpractice.core.model.ModelInfo

sealed interface DownloadState {
    data class Downloading(val bytes: Long, val total: Long) : DownloadState {
        val fraction: Float get() = if (total > 0) bytes.toFloat() / total else 0f
    }

    data object Verifying : DownloadState

    data object Extracting : DownloadState

    data object Done : DownloadState

    /**
     * [licencePage] is set when the server refused the download because the model is gated:
     * the user must accept its licence on that page and add a Hugging Face token.
     */
    data class Failed(val reason: String, val licencePage: String? = null) : DownloadState

    /** True while bytes are moving or the file is being checked or unpacked. */
    val isBusy: Boolean get() = this is Downloading || this is Verifying || this is Extracting
}

/** Thrown when a gated model refuses the download (HTTP 401/403). */
class LicenceRequiredException(val page: String?) :
    Exception("This model is gated. Accept its licence on Hugging Face and add your access token in Settings.")

/** Where to accept a gated model's licence: the Hugging Face model page, or its licence link. */
fun ModelInfo.licencePage(): String? = files.firstNotNullOfOrNull { f ->
    Regex("^https://huggingface\\.co/([^/]+/[^/]+)/").find(f.url)?.let { "https://huggingface.co/${it.groupValues[1]}" }
} ?: licenceUrl

/** Hugging Face page where a user creates a read access token. */
const val HUGGING_FACE_TOKEN_PAGE = "https://huggingface.co/settings/tokens"

/** The combined state of several models shown as one item, such as the listening pack. */
sealed interface PackStatus {
    data object Idle : PackStatus

    /** [fraction] is null while files are checked or unpacked after downloading. */
    data class Working(val fraction: Float?, val stage: Stage) : PackStatus

    data object Ready : PackStatus

    data class Failed(val reason: String, val licencePage: String?) : PackStatus

    enum class Stage { DOWNLOADING, VERIFYING, EXTRACTING }

    companion object {
        fun of(models: List<ModelInfo>, installed: Set<String>, downloads: Map<String, DownloadState>): PackStatus {
            if (models.isEmpty()) return Idle
            if (models.all { it.id in installed }) return Ready
            val pending = models.filter { it.id !in installed }
            val states = pending.mapNotNull { downloads[it.id] }
            states.filterIsInstance<DownloadState.Failed>().firstOrNull()?.let { return Failed(it.reason, it.licencePage) }
            if (states.none { it.isBusy || it == DownloadState.Done }) return Idle
            val stage = when {
                states.any { it is DownloadState.Downloading } -> Stage.DOWNLOADING
                states.any { it is DownloadState.Extracting } -> Stage.EXTRACTING
                else -> Stage.VERIFYING
            }
            val total = models.sumOf { it.sizeBytes }.coerceAtLeast(1)
            val done = models.sumOf { m ->
                val d = downloads[m.id]
                when {
                    m.id in installed -> m.sizeBytes
                    d is DownloadState.Downloading -> d.bytes.coerceAtMost(m.sizeBytes)
                    d != null && d !is DownloadState.Failed -> m.sizeBytes
                    else -> 0L
                }
            }
            return Working(if (stage == Stage.DOWNLOADING) done.toFloat() / total else null, stage)
        }
    }
}
