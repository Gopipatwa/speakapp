package com.speakpractice.feature.live

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.speakpractice.core.audio.AudioRouter
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.design.components.ButtonSize
import com.speakpractice.core.design.components.ConversationBubble
import com.speakpractice.core.design.components.HapticButton
import com.speakpractice.core.design.orb.OrbState
import com.speakpractice.core.design.orb.VoiceOrb
import com.speakpractice.core.model.ChatTurn
import com.speakpractice.core.permissions.AppPermission
import com.speakpractice.core.permissions.R as PermR
import com.speakpractice.core.permissions.RationaleCard
import com.speakpractice.core.permissions.rememberPermissionState
import kotlinx.serialization.Serializable

@Serializable
data class LiveRoute(val partnerId: String, val customTopic: String? = null)

fun NavGraphBuilder.liveScreen(onEnded: () -> Unit, onOpenModels: () -> Unit, onBack: () -> Unit) {
    composable<LiveRoute> { LiveScreen(onEnded, onOpenModels, onBack) }
}

/** A practice phone call: partner, timer, live captions, and call controls at the bottom. */
@Composable
fun LiveScreen(
    onEnded: () -> Unit,
    onOpenModels: () -> Unit,
    onBack: () -> Unit,
    viewModel: LiveViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val mic = rememberPermissionState(AppPermission.MICROPHONE)
    LaunchedEffect(mic.granted) { if (mic.granted) viewModel.start() }
    LaunchedEffect(state.ended) { if (state.ended) onEnded() }
    // Back during a call ends it properly, so the history and feedback are saved.
    BackHandler(enabled = state.phase == LiveUiState.Phase.IN_CALL) { viewModel.end() }

    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface, scheme.surface))),
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                !mic.granted -> Centered {
                    RationaleCard(
                        mic,
                        stringResource(PermR.string.permission_mic_title),
                        stringResource(PermR.string.permission_mic_reason),
                    )
                    TextButton(onClick = onBack) { Text(stringResource(R.string.live_back)) }
                }

                state.phase == LiveUiState.Phase.NO_MODEL -> NoModel(state.error, onOpenModels, onBack)

                else -> Call(state, viewModel)
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun ColumnScope.Call(state: LiveUiState, vm: LiveViewModel) {
    var showTranscript by rememberSaveable { mutableStateOf(false) }
    val connecting = state.phase == LiveUiState.Phase.CONNECTING

    // Header: who you are talking to, and the call timer.
    Text(state.partner.name, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
    Text(state.partner.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        if (connecting) stringResource(R.string.live_calling) else formatTime(state.seconds),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp),
    )

    // The partner: a breathing orb. Tap it to interrupt.
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        VoiceOrb(
            state = if (connecting) OrbState.THINKING else state.orb,
            level = state.level,
            size = 260.dp,
            description = statusText(state),
            modifier = Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = vm::interrupt),
        )
    }

    // Status and live captions.
    AnimatedContent(statusText(state), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "status") { s ->
        Text(s, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Caption(state)
    AnimatedVisibility(state.error != null) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable { vm.dismissError() },
        ) {
            Text(
                state.error.orEmpty(),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp),
            )
        }
    }

    // Call controls.
    Row(
        Modifier.fillMaxWidth().widthIn(max = 420.dp).padding(top = 20.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        CallToggle(
            icon = if (state.muted) DesignR.drawable.ic_mic_off else DesignR.drawable.ic_mic,
            label = stringResource(if (state.muted) R.string.live_unmute else R.string.live_mute),
            checked = state.muted,
            enabled = !connecting,
            onClick = vm::toggleMute,
        )
        val (outIcon, outLabel) = when (state.output) {
            AudioRouter.Output.SPEAKER -> DesignR.drawable.ic_volume to R.string.live_speaker
            AudioRouter.Output.EARPIECE -> DesignR.drawable.ic_ear to R.string.live_earpiece
            AudioRouter.Output.HEADSET -> DesignR.drawable.ic_headset to R.string.live_headset
        }
        CallToggle(
            icon = outIcon,
            label = stringResource(outLabel),
            checked = state.output == AudioRouter.Output.SPEAKER,
            enabled = !connecting && state.outputs.size > 1,
            onClick = vm::toggleOutput,
        )
        CallToggle(
            icon = DesignR.drawable.ic_chat,
            label = stringResource(R.string.live_transcript),
            checked = showTranscript,
            enabled = state.transcript.isNotEmpty(),
            onClick = { showTranscript = !showTranscript },
        )
    }
    EndCallButton(onClick = vm::end, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))

    if (showTranscript) {
        ModalBottomSheet(onDismissRequest = { showTranscript = false }) {
            Transcript(state.transcript, state.partner.name)
        }
    }
}

@Composable
private fun statusText(state: LiveUiState): String = when {
    state.hangingUp -> stringResource(R.string.live_hung_up, state.partner.name)
    state.phase == LiveUiState.Phase.CONNECTING -> stringResource(R.string.live_connecting, state.partner.name)
    state.muted -> stringResource(R.string.live_status_muted)
    state.orb == OrbState.LISTENING -> stringResource(R.string.live_status_listening)
    state.orb == OrbState.THINKING -> stringResource(R.string.live_status_thinking, state.partner.name)
    state.orb == OrbState.SPEAKING -> stringResource(R.string.live_status_speaking)
    else -> ""
}

/** The line being spoken right now: the learner's words while listening, otherwise the partner's. */
@Composable
private fun Caption(state: LiveUiState) {
    val listening = state.orb == OrbState.LISTENING
    val text = if (listening) state.userLine else state.partnerLine
    Text(
        text.ifBlank { " " },
        style = MaterialTheme.typography.headlineSmall,
        color = if (listening) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .padding(top = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun CallToggle(icon: Int, label: String, checked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconToggleButton(
            checked = checked,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            },
            enabled = enabled,
            shapes = IconButtonDefaults.toggleableShapes(),
            modifier = Modifier.size(72.dp),
        ) { Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(30.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun EndCallButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.live_end)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
            modifier = Modifier.size(width = 112.dp, height = 72.dp),
        ) { Icon(painterResource(DesignR.drawable.ic_call_end), contentDescription = label, modifier = Modifier.size(36.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Transcript(turns: List<ChatTurn>, partnerName: String) {
    val list = rememberLazyListState()
    LaunchedEffect(turns.size) { if (turns.isNotEmpty()) list.scrollToItem(turns.lastIndex) }
    LazyColumn(
        state = list,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(turns) { ChatBubble(it, partnerName) }
        item { Spacer(Modifier.size(24.dp)) }
    }
}

@Composable
private fun ChatBubble(turn: ChatTurn, partnerName: String) =
    ConversationBubble(turn.text, turn.fromUser, if (turn.fromUser) stringResource(R.string.live_you) else partnerName)

@Composable
private fun NoModel(error: String?, onOpenModels: () -> Unit, onBack: () -> Unit) = Centered {
    VoiceOrb(OrbState.IDLE, 0f, size = 180.dp, description = "")
    Text(stringResource(R.string.live_no_model), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(stringResource(R.string.live_no_model_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
    HapticButton(stringResource(R.string.live_open_models), onOpenModels, size = ButtonSize.LARGE)
    TextButton(onClick = onBack) { Text(stringResource(R.string.live_back)) }
}

private fun formatTime(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)
