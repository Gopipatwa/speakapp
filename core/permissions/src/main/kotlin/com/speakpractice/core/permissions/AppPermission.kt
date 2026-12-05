package com.speakpractice.core.permissions

import android.Manifest
import android.os.Build

/** Every runtime permission the app asks for, with the Android version that needs it. */
enum class AppPermission(val manifestName: String, val minSdk: Int, val required: Boolean) {
    MICROPHONE(Manifest.permission.RECORD_AUDIO, 1, required = true),
    NOTIFICATIONS(Manifest.permission.POST_NOTIFICATIONS, Build.VERSION_CODES.TIRAMISU, required = false),
    BLUETOOTH(Manifest.permission.BLUETOOTH_CONNECT, Build.VERSION_CODES.S, required = false),
    ;

    /** False on older Android versions where the permission does not exist (treated as granted). */
    val appliesHere: Boolean get() = Build.VERSION.SDK_INT >= minSdk
}

/** The four cases the UI must handle. */
enum class PermissionStatus { GRANTED, NOT_ASKED, DENIED, PERMANENTLY_DENIED }
