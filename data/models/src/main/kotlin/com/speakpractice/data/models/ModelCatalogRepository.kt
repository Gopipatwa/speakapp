package com.speakpractice.data.models

import android.content.Context
import com.speakpractice.core.model.ModelCatalog
import com.speakpractice.core.model.ModelInfo
import com.speakpractice.core.model.ModelKind
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

/** Reads models.json (bundled from catalog/models.json at the repository root). */
@Singleton
class ModelCatalogRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val catalog: ModelCatalog by lazy {
        val text = context.assets.open("models.json").bufferedReader().use { it.readText() }
        parse(text)
    }

    fun all(kind: ModelKind): List<ModelInfo> = catalog.models.filter { it.kind == kind }

    fun byId(id: String): ModelInfo? = catalog.models.firstOrNull { it.id == id }

    fun byEngine(kind: ModelKind, engine: String): List<ModelInfo> = all(kind).filter { it.engine == engine }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): ModelCatalog = json.decodeFromString(ModelCatalog.serializer(), text)
    }
}
