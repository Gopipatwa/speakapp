package com.speakpractice.data.models

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Where downloaded models live: app-private storage, so no storage permission is needed.
 * Each model has its own folder; a ".complete" marker means it is fully installed.
 */
@Singleton
class ModelStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val root = File(context.filesDir, "models").apply { mkdirs() }

    private val _installed = MutableStateFlow(scan())
    val installed: StateFlow<Set<String>> = _installed

    fun dir(modelId: String): File = File(root, modelId).apply { mkdirs() }

    fun isInstalled(modelId: String): Boolean = File(File(root, modelId), MARKER).exists()

    fun markInstalled(modelId: String) {
        File(dir(modelId), MARKER).writeText(System.currentTimeMillis().toString())
        refresh()
    }

    fun delete(modelId: String) {
        File(root, modelId).deleteRecursively()
        refresh()
    }

    /** Finds the first file in a model's folder (searching sub-folders) whose name matches. */
    fun findFile(modelId: String, predicate: (File) -> Boolean): File? =
        File(root, modelId).walkTopDown().firstOrNull { it.isFile && predicate(it) }

    fun findDir(modelId: String, name: String): File? =
        File(root, modelId).walkTopDown().firstOrNull { it.isDirectory && it.name == name }

    fun sizeOnDisk(modelId: String): Long = File(root, modelId).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    /** Space used by every downloaded model together. */
    fun totalSizeOnDisk(): Long = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    /** Free space left where models are stored. */
    fun freeSpace(): Long = root.usableSpace

    fun refresh() {
        _installed.value = scan()
    }

    private fun scan(): Set<String> =
        root.listFiles()?.filter { File(it, MARKER).exists() }?.map { it.name }?.toSet() ?: emptySet()

    private companion object {
        const val MARKER = ".complete"
    }
}
