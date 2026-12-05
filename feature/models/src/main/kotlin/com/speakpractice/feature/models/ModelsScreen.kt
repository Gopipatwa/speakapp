package com.speakpractice.feature.models

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.speakpractice.core.design.components.WavyDownloadProgress
import com.speakpractice.core.design.components.formatMegabytes
import com.speakpractice.core.model.ModelInfo
import com.speakpractice.core.model.ModelKind
import com.speakpractice.data.models.DownloadState
import com.speakpractice.data.models.HUGGING_FACE_TOKEN_PAGE
import kotlinx.serialization.Serializable

@Serializable
data object ModelsRoute

fun NavGraphBuilder.modelsScreen(onOpenSettings: () -> Unit) {
    composable<ModelsRoute> { ModelsScreen(onOpenSettings) }
}

@Composable
fun ModelsScreen(onOpenSettings: () -> Unit = {}, viewModel: ModelsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var importTarget by remember { mutableStateOf<ModelInfo?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = importTarget
        if (uri != null && target != null) viewModel.import(target, uri)
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.models_title)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(stringResource(R.string.models_ram, state.ramGb), style = MaterialTheme.typography.bodyMedium)
                state.speedTest?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            }
            item { Header(stringResource(R.string.models_chat)) }
            items(state.chat, key = { it.info.id }) { card ->
                ModelCardView(card, viewModel, onImport = {
                    importTarget = card.info
                    picker.launch(arrayOf("*/*"))
                })
            }
            item { Header(stringResource(R.string.models_speech)) }
            items(state.speech, key = { it.info.id }) { ModelCardView(it, viewModel, onImport = null) }
            item { Header(stringResource(R.string.models_voices)) }
            items(state.voices, key = { it.info.id }) {
                ModelCardView(it, viewModel, onImport = null, playingSample = state.playingSample == it.info.id)
            }
        }
    }
    state.licenceHelp?.let { help -> LicenceDialog(help, onOpenSettings, viewModel::dismissLicenceHelp) }
}

/** Gated models need two things done on huggingface.co. This dialog links straight to both pages. */
@Composable
private fun LicenceDialog(help: LicenceHelp, onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.models_licence_title, help.modelName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.models_licence_intro))
                Text(stringResource(R.string.models_licence_step1), style = MaterialTheme.typography.bodyMedium)
                help.modelPage?.let { page ->
                    OutlinedButton(onClick = { uri.openUri(page) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.models_licence_open_page))
                    }
                    Text(page, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.models_licence_step2), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { uri.openUri(HUGGING_FACE_TOKEN_PAGE) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.models_licence_open_tokens))
                }
                Text(stringResource(R.string.models_licence_step3), style = MaterialTheme.typography.bodyMedium)
                if (help.hasToken) {
                    Text(stringResource(R.string.models_licence_has_token), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onOpenSettings()
            }) { Text(stringResource(R.string.models_licence_settings)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.models_licence_close)) } },
    )
}

@Composable
private fun Header(text: String) = Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))

@Composable
private fun ModelCardView(card: ModelCard, vm: ModelsViewModel, onImport: (() -> Unit)?, playingSample: Boolean = false) {
    val m = card.info
    val container = if (card.selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(m.displayName, style = MaterialTheme.typography.titleMedium)
            Text(m.description, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick = {}, label = { Text(formatMegabytes(m.sizeBytes)) })
                if (m.kind == ModelKind.CHAT) {
                    AssistChip(onClick = {}, label = { Text(stringResource(R.string.models_min_ram, m.minRamGb)) })
                    AssistChip(onClick = {}, label = { Text(m.speedTier.name.lowercase().replaceFirstChar { it.uppercase() }) })
                }
                m.accent?.let { AssistChip(onClick = {}, label = { Text(it) }) }
                if (card.recommended) AssistChip(onClick = {}, label = { Text(stringResource(R.string.models_recommended)) })
                if (!card.fitsRam) AssistChip(onClick = {}, label = { Text(stringResource(R.string.models_too_big)) })
                if (m.requiresToken) AssistChip(onClick = {}, label = { Text(stringResource(R.string.models_gated)) })
            }
            Text(stringResource(R.string.models_licence, m.licence), style = MaterialTheme.typography.labelSmall)

            when (val d = card.download) {
                is DownloadState.Downloading -> {
                    WavyDownloadProgress(d.fraction, "${formatMegabytes(d.bytes)} / ${formatMegabytes(d.total)}")
                    TextButton(onClick = { vm.cancel(m) }) { Text(stringResource(R.string.models_cancel)) }
                }

                DownloadState.Verifying -> Text(stringResource(R.string.models_verifying))

                DownloadState.Extracting -> Text(stringResource(R.string.models_extracting))

                is DownloadState.Failed -> {
                    Text(d.reason, color = MaterialTheme.colorScheme.error)
                    if (d.licencePage != null) {
                        FilledTonalButton(onClick = { vm.showLicenceHelp(m) }) { Text(stringResource(R.string.models_licence_fix)) }
                    }
                }

                else -> Unit
            }
            val busy = card.download is DownloadState.Downloading || card.download is DownloadState.Verifying ||
                card.download is DownloadState.Extracting
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (m.sampleUrl != null) {
                    OutlinedButton(onClick = { vm.toggleSample(m) }) {
                        Text(stringResource(if (playingSample) R.string.models_sample_stop else R.string.models_sample_play))
                    }
                }
                if (card.installed) {
                    if (m.kind == ModelKind.CHAT) {
                        FilledTonalButton(onClick = { vm.select(m) }, enabled = !card.selected) {
                            Text(stringResource(if (card.selected) R.string.models_in_use else R.string.models_use))
                        }
                        OutlinedButton(onClick = { vm.runSpeedTest(m) }) { Text(stringResource(R.string.models_speed_test)) }
                    }
                    TextButton(onClick = { vm.delete(m) }) { Text(stringResource(R.string.models_delete)) }
                } else if (!busy) {
                    FilledTonalButton(onClick = { vm.download(m) }) { Text(stringResource(R.string.models_download)) }
                    if (onImport != null) OutlinedButton(onClick = onImport) { Text(stringResource(R.string.models_import)) }
                }
            }
        }
    }
}
