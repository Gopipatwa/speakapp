package com.speakpractice.app.navigation

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.speakpractice.app.R
import com.speakpractice.core.permissions.AppPermission
import com.speakpractice.core.permissions.PermissionStatus
import com.speakpractice.core.permissions.R as PermR
import com.speakpractice.core.permissions.RationaleCard
import com.speakpractice.core.permissions.rememberPermissionState

/** Asks for Bluetooth access in context: the first time a Bluetooth headset is connected. */
@Composable
fun BluetoothHeadsetPrompt() {
    if (!AppPermission.BLUETOOTH.appliesHere) return
    val context = LocalContext.current
    val bt = rememberPermissionState(AppPermission.BLUETOOTH)
    var show by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                val headset = added.any {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
                if (headset && bt.status == PermissionStatus.NOT_ASKED) show = true
            }
        }
        audio.registerAudioDeviceCallback(callback, null)
        onDispose { audio.unregisterAudioDeviceCallback(callback) }
    }

    if (show && !bt.granted) {
        AlertDialog(
            onDismissRequest = { show = false },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.bt_dismiss)) } },
            text = {
                RationaleCard(bt, stringResource(PermR.string.permission_bt_title), stringResource(PermR.string.permission_bt_reason))
            },
        )
    }
}
