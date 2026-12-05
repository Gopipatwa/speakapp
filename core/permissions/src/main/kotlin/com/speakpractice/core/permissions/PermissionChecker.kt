package com.speakpractice.core.permissions

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.edit

/**
 * Works out a permission's status. Android does not say "never asked" vs "permanently denied",
 * so we remember whether we have asked before.
 */
object PermissionChecker {
    private const val PREFS = "permission_state"

    fun status(activity: Activity, permission: AppPermission): PermissionStatus {
        if (!permission.appliesHere) return PermissionStatus.GRANTED
        val granted = ContextCompat.checkSelfPermission(activity, permission.manifestName) == PackageManager.PERMISSION_GRANTED
        if (granted) return PermissionStatus.GRANTED
        val asked = prefs(activity).getBoolean(permission.name, false)
        return when {
            !asked -> PermissionStatus.NOT_ASKED
            activity.shouldShowRequestPermissionRationale(permission.manifestName) -> PermissionStatus.DENIED
            else -> PermissionStatus.PERMANENTLY_DENIED
        }
    }

    fun markAsked(context: Context, permission: AppPermission) =
        prefs(context).edit { putBoolean(permission.name, true) }

    fun openAppSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
