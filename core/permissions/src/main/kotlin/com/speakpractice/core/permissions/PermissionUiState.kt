package com.speakpractice.core.permissions

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** UI-facing state for one permission. Re-checked every time the app returns to the foreground. */
@Stable
class PermissionUiState internal constructor(
    val permission: AppPermission,
    private val context: Context,
    private val launch: () -> Unit,
) {
    var status by mutableStateOf(PermissionStatus.NOT_ASKED)
        internal set

    val granted: Boolean get() = status == PermissionStatus.GRANTED

    /** Asks Android, or opens app settings if Android will not ask again. */
    fun request() {
        if (status == PermissionStatus.PERMANENTLY_DENIED) {
            PermissionChecker.openAppSettings(context)
        } else {
            launch()
        }
    }
}

@Composable
fun rememberPermissionState(permission: AppPermission, onResult: (Boolean) -> Unit = {}): PermissionUiState {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var holder: PermissionUiState? = null
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        PermissionChecker.markAsked(context, permission)
        holder?.status = PermissionChecker.status(activity, permission)
        onResult(granted)
    }
    val state = remember(permission) {
        PermissionUiState(permission, context) { launcher.launch(permission.manifestName) }.also {
            it.status = PermissionChecker.status(activity, permission)
        }
    }
    holder = state
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        state.status = PermissionChecker.status(activity, permission)
    }
    return state
}

private fun Context.findActivity(): Activity {
    var c = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    error("Permission state needs an Activity context")
}
