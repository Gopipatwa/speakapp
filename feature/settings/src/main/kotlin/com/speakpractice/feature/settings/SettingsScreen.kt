package com.speakpractice.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.speakpractice.core.model.LiveVoiceEngine
import com.speakpractice.core.model.SttEngine
import com.speakpractice.core.model.VoiceGender
import com.speakpractice.core.permissions.AppPermission
import com.speakpractice.core.permissions.R as PermR
import com.speakpractice.core.permissions.RationaleCard
import com.speakpractice.core.permissions.rememberPermissionState
import kotlinx.serialization.Serializable

@Serializable
data object SettingsRoute

fun NavGraphBuilder.settingsScreen() {
    composable<SettingsRoute> { SettingsScreen() }
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val notifications = rememberPermissionState(AppPermission.NOTIFICATIONS) { granted -> if (granted) viewModel.setReminders(true) }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_title)) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Label(stringResource(R.string.settings_voice))
            Choice(
                options = VoiceGender.entries,
                selected = s.voiceGender,
                label = { stringResource(if (it == VoiceGender.FEMALE) R.string.voice_female else R.string.voice_male) },
                onSelect = viewModel::setVoice,
            )

            Label(stringResource(R.string.settings_speed, "%.2f".format(s.speechRate)))
            Slider(value = s.speechRate, onValueChange = viewModel::setRate, valueRange = 0.5f..1.5f, steps = 3)

            Label(stringResource(R.string.settings_listener))
            Choice(
                options = listOf(SttEngine.MOONSHINE, SttEngine.WHISPER, SttEngine.SYSTEM),
                selected = s.sttEngine,
                label = {
                    stringResource(
                        when (it) {
                            SttEngine.MOONSHINE -> R.string.stt_moonshine
                            SttEngine.WHISPER -> R.string.stt_whisper
                            SttEngine.SYSTEM -> R.string.stt_system
                        },
                    )
                },
                onSelect = viewModel::setStt,
            )
            Text(stringResource(R.string.settings_listener_help), style = MaterialTheme.typography.bodySmall)

            Label(stringResource(R.string.settings_live_voice))
            Choice(
                options = LiveVoiceEngine.entries,
                selected = s.liveVoiceEngine,
                label = { stringResource(if (it == LiveVoiceEngine.SYSTEM) R.string.live_voice_system else R.string.live_voice_piper) },
                onSelect = viewModel::setLiveVoice,
            )

            HorizontalDivider()
            SwitchRow(stringResource(R.string.settings_hindi), s.hindiHints, viewModel::setHindi)
            SwitchRow(stringResource(R.string.settings_reminders), s.remindersEnabled && notifications.granted) { on ->
                if (on && !notifications.granted) notifications.request() else viewModel.setReminders(on)
            }
            if (s.remindersEnabled && !notifications.granted) {
                RationaleCard(
                    notifications,
                    stringResource(PermR.string.permission_notif_title),
                    stringResource(PermR.string.permission_notif_reason),
                )
            }

            HorizontalDivider()
            Label(stringResource(R.string.settings_token))
            TokenField(saved = s.huggingFaceToken, onSave = viewModel::setToken)
            Text(stringResource(R.string.settings_token_help), style = MaterialTheme.typography.bodySmall)

            HorizontalDivider()
            Label(stringResource(R.string.settings_about))
            Text(stringResource(R.string.settings_about_body), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@Composable
private fun <T> Choice(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(label(option)) }
        }
    }
}

@Composable
private fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** The token is only stored when the user taps Save, never while typing. */
@Composable
private fun TokenField(saved: String, onSave: (String) -> Unit) {
    var draft by rememberSaveable(saved) { mutableStateOf(saved) }
    var visible by rememberSaveable { mutableStateOf(false) }
    val trimmed = draft.trim()
    val changed = trimmed != saved
    val looksValid = trimmed.isEmpty() || trimmed.startsWith("hf_")
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (changed && looksValid) onSave(trimmed) }),
        label = { Text(stringResource(R.string.settings_token_hint)) },
        isError = !looksValid,
        supportingText = {
            when {
                !looksValid -> Text(stringResource(R.string.settings_token_invalid))
                !changed && saved.isNotEmpty() -> Text(stringResource(R.string.settings_token_saved))
                changed -> Text(stringResource(R.string.settings_token_unsaved))
            }
        },
        trailingIcon = {
            TextButton(onClick = { visible = !visible }) {
                Text(stringResource(if (visible) R.string.settings_token_hide else R.string.settings_token_show))
            }
        },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onSave(trimmed) }, enabled = changed && looksValid) { Text(stringResource(R.string.settings_token_save)) }
        if (saved.isNotEmpty()) {
            OutlinedButton(onClick = {
                draft = ""
                onSave("")
            }) { Text(stringResource(R.string.settings_token_remove)) }
        }
    }
}
