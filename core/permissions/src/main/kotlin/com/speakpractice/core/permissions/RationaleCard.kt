package com.speakpractice.core.permissions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.speakpractice.core.design.components.HapticButton

/**
 * The reusable "why we need this" card. Shows "Allow" or, when Android will not ask again,
 * "Open settings". Shown in onboarding and again in context when a feature needs the permission.
 */
@Composable
fun RationaleCard(
    state: PermissionUiState,
    title: String,
    reason: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(reason, style = MaterialTheme.typography.bodyMedium)
            val label = when (state.status) {
                PermissionStatus.PERMANENTLY_DENIED -> stringResource(R.string.permission_open_settings)
                PermissionStatus.GRANTED -> stringResource(R.string.permission_allowed)
                else -> stringResource(R.string.permission_allow)
            }
            HapticButton(text = label, onClick = state::request, enabled = !state.granted)
            if (state.status == PermissionStatus.PERMANENTLY_DENIED) {
                Text(stringResource(R.string.permission_settings_help), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
