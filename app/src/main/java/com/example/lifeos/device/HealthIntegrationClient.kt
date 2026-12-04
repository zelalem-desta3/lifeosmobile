package com.example.lifeos.device

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

enum class HealthConnectAvailability(val label: String) {
    AVAILABLE_SYSTEM("Available (Android System Health Connect)"),
    AVAILABLE_APK("Available (Health Connect Companion App)"),
    UNAVAILABLE_ON_DEVICE("Unavailable on this device"),
}

data class HealthConnectStatus(
    val availability: HealthConnectAvailability,
    val availableOnDevice: Boolean,
    val permissionGranted: Boolean,
    val privacyAiOptIn: Boolean,
    val summary: String,
)

data class HealthLogEntry(
    val sleepHours: Double? = null,
    val activityMinutes: Int? = null,
    val exerciseType: String = "",
    val nutritionNote: String = "",
)

/**
 * Pure AndroidX / PackageManager Health Connect probe with zero Play Services dependency
 * and strict privacy boundaries. Never fabricates step, sleep, or heart-rate counts when unavailable.
 */
class HealthIntegrationClient(private val context: Context) {

    fun inspectStatus(privacyAiOptIn: Boolean, permissionGrantedByUser: Boolean = false): HealthConnectStatus {
        val pm = context.packageManager
        val hasHealthDataPkg = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo("com.google.android.apps.healthdata", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo("com.google.android.apps.healthdata", 0)
            }
            true
        }.getOrDefault(false)

        val hasRationaleIntent = runCatching {
            val intent = Intent("androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE")
            pm.queryIntentActivities(intent, 0).isNotEmpty()
        }.getOrDefault(false)

        val availability = when {
            Build.VERSION.SDK_INT >= 34 && (hasRationaleIntent || hasHealthDataPkg) -> HealthConnectAvailability.AVAILABLE_SYSTEM
            hasHealthDataPkg || hasRationaleIntent -> HealthConnectAvailability.AVAILABLE_APK
            else -> HealthConnectAvailability.UNAVAILABLE_ON_DEVICE
        }

        val available = availability != HealthConnectAvailability.UNAVAILABLE_ON_DEVICE
        val granted = available && permissionGrantedByUser
        val summary = when {
            !available -> "Health Connect is not installed on this device (e.g., Huawei EMUI / offline emulator). Manual Sleep, Activity & Nutrition logs remain active locally."
            !granted -> "${availability.label} detected. Grant optional Health Connect read access or continue with local Sleep/Activity logging."
            else -> "${availability.label} active. Health metrics stay local unless AI sharing opt-in is enabled."
        }
        return HealthConnectStatus(
            availability = availability,
            availableOnDevice = available,
            permissionGranted = granted,
            privacyAiOptIn = privacyAiOptIn,
            summary = summary,
        )
    }
}
