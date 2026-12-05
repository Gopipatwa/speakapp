package com.speakpractice.data.models

import com.speakpractice.core.model.ModelFile
import com.speakpractice.core.model.ModelInfo
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Downloads models once, with real progress, resume, checksum check and archive extraction.
 * Runs in its own scope so a download keeps going when the user leaves the screen.
 */
@Singleton
class ModelDownloader @Inject constructor(
    private val store: ModelStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = mutableMapOf<String, Job>()

    private val _states = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val states: StateFlow<Map<String, DownloadState>> = _states

    fun start(model: ModelInfo, huggingFaceToken: String = "") {
        if (jobs[model.id]?.isActive == true) return
        jobs[model.id] = scope.launch {
            runCatching { download(model, huggingFaceToken) }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) return@onFailure
                    val page = (e as? LicenceRequiredException)?.let { model.licencePage() }
                    set(model.id, DownloadState.Failed(e.message ?: e.javaClass.simpleName, page))
                }
        }
    }

    fun cancel(modelId: String) {
        jobs.remove(modelId)?.cancel()
        _states.update { it - modelId }
    }

    private suspend fun download(model: ModelInfo, token: String) {
        val dir = store.dir(model.id)
        val total = model.files.sumOf { it.sizeBytes }.takeIf { it > 0 } ?: model.sizeBytes
        var doneBefore = 0L
        for (file in model.files) {
            val target = File(dir, file.fileName)
            fetch(file, target, token) { bytes -> set(model.id, DownloadState.Downloading(doneBefore + bytes, total)) }
            file.sha256?.let { expected ->
                set(model.id, DownloadState.Verifying)
                val actual = sha256(target)
                if (!actual.equals(expected, ignoreCase = true)) {
                    target.delete()
                    error("Checksum mismatch for ${file.fileName}")
                }
            }
            if (file.archive) {
                set(model.id, DownloadState.Extracting)
                ArchiveExtractor.extractTarBz2(target, dir)
                target.delete()
            }
            doneBefore += file.sizeBytes
        }
        store.markInstalled(model.id)
        set(model.id, DownloadState.Done)
    }

    private suspend fun fetch(file: ModelFile, target: File, token: String, onProgress: (Long) -> Unit) {
        val partial = File(target.path + ".part")
        if (target.exists()) {
            onProgress(target.length())
            return
        }
        var existing = if (partial.exists()) partial.length() else 0L
        val conn = (URI(file.url).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
            if (token.isNotBlank() && file.url.contains("huggingface.co")) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }
        try {
            when (conn.responseCode) {
                HttpURLConnection.HTTP_PARTIAL -> Unit
                HttpURLConnection.HTTP_OK -> existing = 0L
                401, 403 -> throw LicenceRequiredException(null)
                else -> error("Download failed: HTTP ${conn.responseCode}")
            }
            conn.inputStream.use { input ->
                FileOutputStream(partial, existing > 0).use { out ->
                    val buf = ByteArray(256 * 1024)
                    var bytes = existing
                    var lastReport = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        bytes += n
                        if (bytes - lastReport > 512 * 1024) {
                            onProgress(bytes)
                            lastReport = bytes
                        }
                    }
                    onProgress(bytes)
                }
            }
        } finally {
            conn.disconnect()
        }
        check(partial.renameTo(target)) { "Could not save ${file.fileName}" }
    }

    private fun set(id: String, state: DownloadState) = _states.update { it + (id to state) }

    companion object {
        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(1024 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    digest.update(buf, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
