package com.speakpractice.data.models

import java.io.File
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream

/** Extracts the .tar.bz2 model archives published by sherpa-onnx. */
object ArchiveExtractor {
    fun extractTarBz2(archive: File, destination: File) {
        val root = destination.canonicalFile
        TarArchiveInputStream(BZip2CompressorInputStream(archive.inputStream().buffered())).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                val out = File(root, entry.name).canonicalFile
                // Refuse entries that would escape the destination folder.
                require(out.path.startsWith(root.path + File.separator) || out == root) { "Unsafe archive entry ${entry.name}" }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { tar.copyTo(it) }
                }
            }
        }
    }
}
