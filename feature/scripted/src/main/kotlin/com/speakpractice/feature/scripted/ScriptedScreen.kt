package com.speakpractice.feature.scripted

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.design.components.FriendlyLoading
import com.speakpractice.core.design.components.LabeledIconButton
import com.speakpractice.core.design.components.LiveCaptions
import com.speakpractice.core.design.orb.OrbState
import com.speakpractice.core.design.orb.VoiceOrb
import com.speakpractice.core.permissions.AppPermission
import com.speakpractice.core.permissions.R as PermR
import com.speakpractice.core.permissions.RationaleCard
import com.speakpractice.core.permissions.rememberPermissionState

@Composable
fun ScriptedScreen(
    onFinished: () -> Unit,
    onBack: () -> Unit,
    viewModel: ScriptedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val mic = rememberPermissionState(AppPermission.MICROPHONE)
    LaunchedEffect(mic.granted) { if (mic.granted) viewModel.start() }
    LaunchedEffect(state.finished) { if (state.finished) onFinished() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_back), stringResource(R.string.scripted_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                !mic.granted -> RationaleCard(
                    state = mic,
                    title = stringResource(PermR.string.permission_mic_title),
                    reason = stringResource(PermR.string.permission_mic_reason),
                )

                state.loading -> FriendlyLoading(stringResource(R.string.scripted_loading))

                else -> PracticeContent(state, viewModel)
            }
        }
    }
}

@Composable
private fun PracticeContent(state: ScriptedUiState, viewModel: ScriptedViewModel) {
    val context = LocalContext.current
    val reducedMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(state.characterName, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.weight(0.3f))
        VoiceOrb(
            state = state.orb,
            level = state.level,
            reducedMotion = reducedMotion,
            description = orbDescription(state.orb),
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = viewModel::interrupt,
            ),
        )
        Spacer(Modifier.height(16.dp))
        LiveCaptions(characterLine = state.characterLine, userLine = state.userLine)
        Spacer(Modifier.weight(0.4f))
        AnimatedVisibility(visible = state.showHint && (state.hint != null || state.hindiHint != null)) {
            Card(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Column(Modifier.padding(16.dp)) {
                    state.hint?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    state.hindiHint?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            LabeledIconButton(DesignR.drawable.ic_replay, stringResource(R.string.scripted_replay), viewModel::replay)
            LabeledIconButton(
                DesignR.drawable.ic_slow,
                stringResource(if (state.slow) R.string.scripted_normal else R.string.scripted_slow),
                viewModel::toggleSlow,
            )
            LabeledIconButton(DesignR.drawable.ic_hint, stringResource(R.string.scripted_hint), viewModel::toggleHint)
            LabeledIconButton(DesignR.drawable.ic_skip, stringResource(R.string.scripted_skip), viewModel::skip)
        }
    }
}

@Composable
private fun orbDescription(state: OrbState): String = stringResource(
    when (state) {
        OrbState.IDLE -> R.string.orb_idle
        OrbState.LISTENING -> R.string.orb_listening
        OrbState.THINKING -> R.string.orb_thinking
        OrbState.SPEAKING -> R.string.orb_speaking
    },
)
