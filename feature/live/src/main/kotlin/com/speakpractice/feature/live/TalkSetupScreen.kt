package com.speakpractice.feature.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.design.components.ButtonSize
import com.speakpractice.core.design.components.HapticButton
import com.speakpractice.core.model.ModelInfo
import kotlinx.serialization.Serializable

@Serializable
data object TalkSetupRoute

fun NavGraphBuilder.talkSetupScreen(onCall: (partnerId: String, customTopic: String?) -> Unit, onBack: () -> Unit) {
    composable<TalkSetupRoute> { TalkSetupScreen(onCall, onBack) }
}

/** Choose who to call before a live practice call starts, or type your own topic. */
@Composable
fun TalkSetupScreen(
    onCall: (partnerId: String, customTopic: String?) -> Unit,
    onBack: () -> Unit,
    viewModel: TalkSetupViewModel = hiltViewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(Partners.all.first().id) }
    var custom by rememberSaveable { mutableStateOf("") }
    val usingCustom = selected == Partners.CUSTOM_ID
    val start = {
        if (usingCustom) onCall(Partners.CUSTOM_ID, custom.trim()) else onCall(selected, null)
    }
    val canStart = !usingCustom || custom.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.setup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(DesignR.drawable.ic_back), stringResource(R.string.live_back)) }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val partner = if (usingCustom) Partners.all.first() else Partners.byId(selected, null)
                    val name = partner.name
                    ui.voices[partner.id]?.let { v ->
                        VoicePanel(
                            partnerName = name,
                            voice = v,
                            playing = ui.playingSample == v.model.id,
                            sampleFailed = ui.sampleFailed,
                            onSample = { viewModel.toggleSample(v) },
                            onDownload = { viewModel.download(v) },
                            onUse = { viewModel.useNeuralVoices() },
                        )
                    }
                    HapticButton(
                        stringResource(R.string.setup_call, name),
                        start,
                        Modifier.fillMaxWidth(),
                        enabled = canStart,
                        size = ButtonSize.LARGE,
                    )
                }
            }
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.setup_subtitle),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(Partners.all, key = { it.id }) { p ->
                PartnerCard(p, selected == p.id, ui.voices[p.id]) { selected = p.id }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                CustomTopicCard(
                    text = custom,
                    selected = usingCustom,
                    onText = {
                        custom = it
                        selected = Partners.CUSTOM_ID
                    },
                    onSelect = { selected = Partners.CUSTOM_ID },
                    onDone = { if (custom.isNotBlank()) start() },
                )
            }
        }
    }
}

@Composable
private fun PartnerCard(p: Partner, selected: Boolean, voice: PartnerVoice?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = if (selected) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh),
        border = if (selected) {
            CardDefaults.outlinedCardBorder().copy(
                brush = androidx.compose.ui.graphics.SolidColor(scheme.primary),
            )
        } else {
            null
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) scheme.primary else scheme.secondaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            p.name.removePrefix("Dr ").removePrefix("Ms ").take(1),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (selected) scheme.onPrimary else scheme.onSecondaryContainer,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.title, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
            }
            Text(p.description, style = MaterialTheme.typography.bodyMedium, minLines = 2)
            voice?.let { v ->
                val ready = v.status == PartnerVoice.Status.IN_USE
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(if (ready) DesignR.drawable.ic_check else DesignR.drawable.ic_volume),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (ready) scheme.primary else scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.setup_voice_short, v.model.voiceName()),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** "Kristin (female, American)" becomes "Kristin". */
private fun ModelInfo.voiceName(): String = displayName.substringBefore(" (").trim()

/** The chosen partner's own voice: hear a sample, download it, or switch calls to it. */
@Composable
private fun VoicePanel(
    partnerName: String,
    voice: PartnerVoice,
    playing: Boolean,
    sampleFailed: Boolean,
    onSample: () -> Unit,
    onDownload: () -> Unit,
    onUse: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val m = voice.model
    Surface(shape = MaterialTheme.shapes.large, color = scheme.secondaryContainer) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.setup_voice_title, partnerName, m.voiceName()),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        when (voice.status) {
                            PartnerVoice.Status.MISSING ->
                                stringResource(R.string.setup_voice_missing, m.accent.orEmpty(), m.sizeBytes / 1_000_000)

                            PartnerVoice.Status.DOWNLOADING -> stringResource(R.string.setup_voice_downloading)

                            PartnerVoice.Status.READY_OFF -> stringResource(R.string.setup_voice_off)

                            PartnerVoice.Status.IN_USE -> stringResource(R.string.setup_voice_in_use, m.accent.orEmpty())

                            PartnerVoice.Status.FAILED -> voice.failure ?: stringResource(R.string.setup_voice_failed)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (voice.status == PartnerVoice.Status.FAILED) scheme.error else scheme.onSecondaryContainer,
                    )
                    if (sampleFailed) {
                        Text(
                            stringResource(R.string.setup_sample_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.error,
                        )
                    }
                }
                if (m.sampleUrl != null) {
                    TextButton(onClick = onSample) {
                        Text(stringResource(if (playing) R.string.setup_sample_stop else R.string.setup_sample_play))
                    }
                }
                when (voice.status) {
                    PartnerVoice.Status.MISSING, PartnerVoice.Status.FAILED ->
                        FilledTonalButton(onClick = onDownload) { Text(stringResource(R.string.setup_voice_download)) }

                    PartnerVoice.Status.READY_OFF ->
                        FilledTonalButton(onClick = onUse) { Text(stringResource(R.string.setup_voice_use)) }

                    else -> Unit
                }
            }
            if (voice.status == PartnerVoice.Status.DOWNLOADING) {
                val p = voice.progress
                if (p != null) {
                    LinearWavyProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun CustomTopicCard(text: String, selected: Boolean, onText: (String) -> Unit, onSelect: () -> Unit, onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onSelect,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = if (selected) scheme.tertiaryContainer else scheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.setup_custom_title), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = text,
                onValueChange = onText,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.setup_custom_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onDone() }),
            )
        }
    }
}
