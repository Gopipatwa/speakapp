package com.speakpractice.data.models

import android.content.Context
import android.net.Uri
import com.speakpractice.core.model.ModelInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Imports a model file the user picked with the system file picker (no permission needed).
 * Used for gated models such as Gemma, which the user downloads themselves.
 */
@Singleton
class ModelImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: ModelStore,
) {
    suspend fun import(model: ModelInfo, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = model.files.first().fileName
            val target = File(store.dir(model.id), fileName)
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Could not open the selected file" }
                target.outputStream().use { input.copyTo(it, 1024 * 1024) }
            }
            require(target.length() > 1_000_000) { "That file is too small to be a model" }
            store.markInstalled(model.id)
        }
    }
}
