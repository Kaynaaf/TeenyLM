package com.example.runtime

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import java.io.File
import java.util.Locale

data class DeviceReadinessProfile(
    val deviceLabel: String,
    val androidVersionLabel: String,
    val sdkInt: Int,
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val supportsArm64: Boolean,
    val totalRamMb: Int,
    val availableRamMb: Int,
    val isLowRamSignal: Boolean,
    val isLowRamHardware: Boolean,
    val internalFreeBytes: Long,
    val internalTotalBytes: Long
) {
    val recommendedMaxModelRamMb: Int
        get() = (availableRamMb * 0.65f).toInt().coerceAtLeast(256)
}

object DeviceReadinessInspector {

    fun inspect(context: Context): DeviceReadinessProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1024)
        val availableRamMb = (memInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(256)
        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val primaryAbi = abis.firstOrNull() ?: "unknown"
        val supportsArm64 = abis.any { it.contains("arm64", ignoreCase = true) }

        val statFs = StatFs(context.filesDir.absolutePath)
        val freeBytes = statFs.availableBytes
        val totalBytes = statFs.totalBytes

        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
        val model = Build.MODEL.orEmpty()
        val deviceLabel = "$manufacturer $model".trim().ifEmpty { "Android Device" }

        return DeviceReadinessProfile(
            deviceLabel = deviceLabel,
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            sdkInt = Build.VERSION.SDK_INT,
            primaryAbi = primaryAbi,
            supportedAbis = abis,
            supportsArm64 = supportsArm64,
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            isLowRamSignal = memInfo.lowMemory,
            isLowRamHardware = totalRamMb <= 4300,
            internalFreeBytes = freeBytes,
            internalTotalBytes = totalBytes
        )
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
