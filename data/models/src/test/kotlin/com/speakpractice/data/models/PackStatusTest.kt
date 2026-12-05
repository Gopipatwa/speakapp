package com.speakpractice.data.models

import com.speakpractice.core.model.ModelFile
import com.speakpractice.core.model.ModelInfo
import com.speakpractice.core.model.ModelKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackStatusTest {
    private fun model(id: String, size: Long, url: String = "https://example.com/$id.bin") = ModelInfo(
        id = id,
        kind = ModelKind.STT,
        engine = "sherpa",
        displayName = id,
        sizeBytes = size,
        files = listOf(ModelFile(url = url, fileName = "$id.bin", sizeBytes = size)),
        licence = "MIT",
        licenceUrl = "https://example.com/licence",
    )

    private val stt = model("stt", 60)
    private val vad = model("vad", 40)
    private val pack = listOf(stt, vad)

    @Test
    fun idleWhenNothingStarted() = assertEquals(PackStatus.Idle, PackStatus.of(pack, emptySet(), emptyMap()))

    @Test
    fun readyOnlyWhenEveryModelIsInstalled() {
        assertEquals(PackStatus.Ready, PackStatus.of(pack, setOf("stt", "vad"), emptyMap()))
        assertTrue(PackStatus.of(pack, setOf("stt"), emptyMap()) is PackStatus.Idle)
    }

    @Test
    fun unpackingStillCountsAsWorking() {
        // The bug: after download, Extracting showed the Download button again.
        val s = PackStatus.of(pack, setOf("vad"), mapOf("stt" to DownloadState.Extracting))
        assertEquals(PackStatus.Working(null, PackStatus.Stage.EXTRACTING), s)
    }

    @Test
    fun progressCombinesBothModels() {
        val s = PackStatus.of(pack, setOf("stt"), mapOf("vad" to DownloadState.Downloading(20, 40))) as PackStatus.Working
        assertEquals(0.8f, s.fraction!!, 0.001f)
    }

    @Test
    fun failureCarriesLicencePage() {
        val s = PackStatus.of(pack, emptySet(), mapOf("vad" to DownloadState.Failed("gated", "https://huggingface.co/a/b")))
        assertEquals(PackStatus.Failed("gated", "https://huggingface.co/a/b"), s)
    }

    @Test
    fun licencePageIsTheHuggingFaceRepo() {
        val gemma = model("g", 1, url = "https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/main/model.litertlm")
        assertEquals("https://huggingface.co/litert-community/Gemma3-1B-IT", gemma.licencePage())
        assertEquals("https://example.com/licence", stt.licencePage())
    }
}
