package com.speakpractice.data.models

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.speakpractice.core.model.ModelInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class DeviceInfo @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val totalRamGb: Int by lazy {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        (info.totalMem / 1_073_741_824.0).roundToInt()
    }

    val cpuCores: Int get() = Runtime.getRuntime().availableProcessors()

    val phoneModel: String get() = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    /** The system-on-chip name where Android reports it (API 31+), otherwise the board name. */
    val chip: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MODEL != Build.UNKNOWN) {
            "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}"
        } else {
            Build.HARDWARE
        }

    val abi: String get() = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"

    val androidVersion: String get() = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    /** RAM free right now, in bytes. */
    fun availableRamBytes(): Long {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        return info.availMem
    }

    /** Picks the chat model to suggest for this phone's RAM. */
    fun recommend(models: List<ModelInfo>): ModelInfo? = recommendFor(totalRamGb, models)

    companion object {
        fun recommendFor(ramGb: Int, models: List<ModelInfo>): ModelInfo? {
            val fitting = models.filter { it.minRamGb <= ramGb }
            return fitting.firstOrNull { it.recommended && !it.requiresToken }
                ?: fitting.filter { !it.requiresToken }.maxByOrNull { it.minRamGb }
                ?: models.minByOrNull { it.minRamGb }
        }
    }
}
