package com.speakpractice.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.design.components.ButtonSize
import com.speakpractice.core.design.components.HapticButton
import com.speakpractice.core.design.components.QuietButton
import com.speakpractice.core.design.components.WavyDownloadProgress
import com.speakpractice.core.design.components.formatMegabytes
import com.speakpractice.core.design.orb.OrbState
import com.speakpractice.core.design.orb.VoiceOrb
import com.speakpractice.core.model.VoiceGender
import com.speakpractice.core.permissions.AppPermission
import com.speakpractice.core.permissions.PermissionStatus
import com.speakpractice.core.permissions.PermissionUiState
import com.speakpractice.core.permissions.R as PermR
import com.speakpractice.core.permissions.rememberPermissionState
import com.speakpractice.data.models.PackStatus
import kotlinx.serialization.Serializable

@Serializable
data object OnboardingRoute

fun NavGraphBuilder.onboardingScreen(onDone: () -> Unit) {
    composable<OnboardingRoute> { OnboardingScreen(onDone) }
}

private enum class Step { WELCOME, MICROPHONE, NOTIFICATIONS, VOICE, MODELS }

/**
 * One idea per step: a breathing orb, a big headline, one short sentence and one clear action,
 * all centred. Every step but the microphone can be skipped.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val steps = Step.entries.filter { it != Step.NOTIFICATIONS || AppPermission.NOTIFICATIONS.appliesHere }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val mic = rememberPermissionState(AppPermission.MICROPHONE)
    val notifications = rememberPermissionState(AppPermission.NOTIFICATIONS)
    val next: () -> Unit = {
        if (index < steps.lastIndex) {
            index++
        } else {
            viewModel.finish()
            onDone()
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LinearWavyProgressIndicator(
            progress = { (index + 1f) / steps.size },
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
        )
        Text(
            stringResource(R.string.onb_step_of, index + 1, steps.size),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        AnimatedContent(
            targetState = steps[index],
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith
                    (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "step",
        ) { step ->
            // Centred vertically; scrolls only if a small phone or a large font needs it.
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (step) {
                        Step.WELCOME -> {
                            VoiceOrb(OrbState.IDLE, 0f, size = 260.dp, description = "")
                            Headline(stringResource(R.string.onb_welcome_title))
                            Body(stringResource(R.string.onb_welcome_body))
                        }

                        Step.MICROPHONE -> PermissionStep(
                            mic,
                            icon = DesignR.drawable.ic_mic,
                            title = stringResource(R.string.onb_mic_title),
                            body = stringResource(PermR.string.permission_mic_reason),
                            allow = stringResource(R.string.onb_mic_allow),
                        )

                        Step.NOTIFICATIONS -> PermissionStep(
                            notifications,
                            icon = DesignR.drawable.ic_streak,
                            title = stringResource(R.string.onb_notif_title),
                            body = stringResource(PermR.string.permission_notif_reason),
                            allow = stringResource(R.string.onb_notif_allow),
                        )

                        Step.VOICE -> VoiceStep(state, viewModel::pickVoice)

                        Step.MODELS -> ModelStep(state, viewModel)
                    }
                }
            }
        }
        val step = steps[index]
        val label = when {
            step == Step.MICROPHONE && !mic.granted -> R.string.onb_later
            step == Step.NOTIFICATIONS && !notifications.granted -> R.string.onb_skip
            index == steps.lastIndex -> R.string.onb_start
            else -> R.string.onb_next
        }
        Row(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (index > 0) {
                QuietButton(stringResource(R.string.onb_back), { index-- }, size = ButtonSize.LARGE)
            }
            Spacer(Modifier.weight(1f))
            // Skipping is quieter than a real "next", so the main action always stands out.
            val quiet = label == R.string.onb_later || label == R.string.onb_skip
            HapticButton(stringResource(label), next, size = ButtonSize.LARGE, tonal = quiet)
        }
    }
}

@Composable
private fun Headline(text: String) = Text(
    text,
    style = MaterialTheme.typography.displaySmall,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun Body(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun PermissionStep(state: PermissionUiState, icon: Int, title: String, body: String, allow: String) {
    Box(contentAlignment = Alignment.Center) {
        VoiceOrb(
            if (state.granted) OrbState.LISTENING else OrbState.IDLE,
            if (state.granted) 0.35f else 0f,
            size = 220.dp,
            description = "",
        )
        Icon(
            painterResource(if (state.granted) DesignR.drawable.ic_check else icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(56.dp),
        )
    }
    Headline(title)
    Body(body)
    Spacer(Modifier.height(4.dp))
    when (state.status) {
        PermissionStatus.GRANTED -> Text(
            stringResource(R.string.onb_allowed),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )

        PermissionStatus.PERMANENTLY_DENIED -> {
            HapticButton(stringResource(PermR.string.permission_open_settings), state::request, size = ButtonSize.LARGE)
            Text(
                stringResource(PermR.string.permission_settings_help),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }

        else -> HapticButton(allow, state::request, size = ButtonSize.LARGE)
    }
}

@Composable
private fun VoiceStep(state: OnboardingUiState, onPick: (VoiceGender) -> Unit) {
    VoiceOrb(
        if (state.sampleLevel > 0f) OrbState.SPEAKING else OrbState.IDLE,
        state.sampleLevel,
        size = 220.dp,
        description = "",
    )
    Headline(stringResource(R.string.onb_voice_title))
    Body(stringResource(R.string.onb_voice_body))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        VoiceGender.entries.forEach { g ->
            val label = stringResource(if (g == VoiceGender.FEMALE) R.string.onb_voice_female else R.string.onb_voice_male)
            HapticButton(label, { onPick(g) }, Modifier.weight(1f), size = ButtonSize.LARGE, tonal = g != state.voice)
        }
    }
}

@Composable
private fun ModelStep(state: OnboardingUiState, vm: OnboardingViewModel) {
    val busy = state.speechStatus is PackStatus.Working || state.chatStatus is PackStatus.Working
    VoiceOrb(if (busy) OrbState.THINKING else OrbState.IDLE, 0f, size = 180.dp, description = "")
    Headline(stringResource(R.string.onb_models_title))
    Body(stringResource(R.string.onb_models_body))
    PackCard(
        title = stringResource(R.string.onb_speech_pack),
        detail = stringResource(R.string.onb_speech_pack_detail, formatMegabytes(state.speechPack.sumOf { it.sizeBytes })),
        status = state.speechStatus,
        onDownload = vm::downloadSpeech,
    )
    state.recommended?.let { m ->
        PackCard(
            title = stringResource(R.string.onb_chat_model, m.displayName),
            detail = stringResource(R.string.onb_chat_model_detail, formatMegabytes(m.sizeBytes), state.ramGb),
            status = state.chatStatus,
            onDownload = { vm.downloadChat() },
        )
    }
    Text(
        stringResource(R.string.onb_models_skip),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** One downloadable pack. Downloading, checking and unpacking all count as busy, so it never flips back. */
@Composable
private fun PackCard(title: String, detail: String, status: PackStatus, onDownload: () -> Unit) {
    val ready = status is PackStatus.Ready
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ready) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            when (status) {
                PackStatus.Ready -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(DesignR.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        stringResource(R.string.onb_ready),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                is PackStatus.Working -> {
                    val f = status.fraction
                    if (f != null) {
                        WavyDownloadProgress(f, stringResource(R.string.onb_downloading, (f * 100).toInt()))
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LoadingIndicator(Modifier.size(40.dp))
                            Spacer(Modifier.size(8.dp))
                            Text(
                                stringResource(
                                    if (status.stage == PackStatus.Stage.EXTRACTING) R.string.onb_unpacking else R.string.onb_checking,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }

                is PackStatus.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(status.reason, color = MaterialTheme.colorScheme.error)
                    HapticButton(stringResource(R.string.onb_retry), onDownload)
                }

                PackStatus.Idle -> HapticButton(stringResource(R.string.onb_download), onDownload)
            }
        }
    }
}
