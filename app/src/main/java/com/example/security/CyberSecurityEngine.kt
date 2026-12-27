package com.example.security

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import com.example.data.local.SecurityReportDao
import com.example.data.local.SecurityReportEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

enum class ThreatSeverity { LOW, MEDIUM, HIGH }

data class AppSecurityAudit(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val sensitivePermissions: List<String>,
    val riskScore: Int,
    val severity: ThreatSeverity,
    val reason: String
)

data class DeviceSecurityReport(
    val overallRiskScore: Int,
    val riskLevel: String,
    val securityPatch: String,
    val isScreenLockSecure: Boolean,
    val isAdbDebuggingEnabled: Boolean,
    val networkStatus: String,
    val batteryStatus: String,
    val auditedAppsCount: Int,
    val flaggedApps: List<AppSecurityAudit>,
    val osLimitationsNote: String,
    val recommendations: List<String>,
    val scannedAtMillis: Long
)

class CyberSecurityEngine(
    private val context: Context,
    private val reportDao: SecurityReportDao
) {
    val recentReports: Flow<List<SecurityReportEntity>> = reportDao.observeRecent()

    suspend fun runFullDeviceAudit(): DeviceSecurityReport = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val uniquePackages = resolved.map { it.activityInfo.packageName }.distinct()
        val audited = mutableListOf<AppSecurityAudit>()

        for (pkg in uniquePackages) {
            if (pkg == context.packageName) continue
            val pkgInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(
                        pkg,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
                }
            }.getOrNull() ?: continue

            val appInfo = pkgInfo.applicationInfo ?: continue
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val label = pm.getApplicationLabel(appInfo).toString()
            val requested = pkgInfo.requestedPermissions?.toList().orEmpty()

            val sensitive = mutableListOf<String>()
            var appScore = 0

            if (Manifest.permission.READ_SMS in requested || Manifest.permission.RECEIVE_SMS in requested) {
                sensitive.add("SMS Access")
                appScore += if (isSystem) 5 else 24
            }
            if (Manifest.permission.RECORD_AUDIO in requested) {
                sensitive.add("Microphone")
                appScore += if (isSystem) 3 else 14
            }
            if (Manifest.permission.CAMERA in requested) {
                sensitive.add("Camera")
                appScore += if (isSystem) 3 else 12
            }
            if (Manifest.permission.ACCESS_FINE_LOCATION in requested) {
                sensitive.add("Precise Location")
                appScore += if (isSystem) 3 else 12
            }
            if (Manifest.permission.READ_CONTACTS in requested) {
                sensitive.add("Contacts")
                appScore += if (isSystem) 2 else 10
            }
            if (Manifest.permission.SYSTEM_ALERT_WINDOW in requested) {
                sensitive.add("Screen Overlay")
                appScore += if (isSystem) 5 else 22
            }
            if ("android.permission.REQUEST_INSTALL_PACKAGES" in requested) {
                sensitive.add("APK Installer")
                appScore += if (isSystem) 4 else 25
            }

            if (!isSystem && sensitive.size >= 4) {
                appScore += 18
            }

            val cappedScore = appScore.coerceIn(0, 100)
            if (cappedScore >= 35) {
                val severity = when {
                    cappedScore >= 65 -> ThreatSeverity.HIGH
                    cappedScore >= 45 -> ThreatSeverity.MEDIUM
                    else -> ThreatSeverity.LOW
                }
                audited.add(
                    AppSecurityAudit(
                        packageName = pkg,
                        appName = label,
                        isSystemApp = isSystem,
                        sensitivePermissions = sensitive,
                        riskScore = cappedScore,
                        severity = severity,
                        reason = "Combines ${sensitive.joinToString(", ")}"
                    )
                )
            }
        }

        val sortedFlagged = audited.sortedByDescending { it.riskScore }

        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val isDeviceSecure = km.isDeviceSecure

        val adbEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)

        val securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Build.VERSION.SECURITY_PATCH
        } else {
            "API ${Build.VERSION.SDK_INT}"
        }

        val networkStatus = inspectNetworkSecurity()
        val batteryStatus = inspectBatteryHealth()

        var deviceRisk = 8
        if (!isDeviceSecure) deviceRisk += 28
        if (adbEnabled) deviceRisk += 18
        if (networkStatus.contains("Unsecured", ignoreCase = true)) deviceRisk += 10
        val highRiskAppsCount = sortedFlagged.count { it.severity == ThreatSeverity.HIGH }
        val medRiskAppsCount = sortedFlagged.count { it.severity == ThreatSeverity.MEDIUM }
        deviceRisk += (highRiskAppsCount * 15) + (medRiskAppsCount * 6)
        val finalRisk = deviceRisk.coerceIn(0, 100)

        val riskLevel = when {
            finalRisk >= 65 -> "HIGH RISK"
            finalRisk >= 35 -> "MODERATE"
            else -> "PROTECTED"
        }

        val recommendations = buildList {
            if (!isDeviceSecure) add("Enable PIN, Pattern, or Biometric lock screen immediately.")
            if (adbEnabled) add("USB Debugging (ADB) is ON — turn it off in Developer Options when not developing.")
            if (highRiskAppsCount > 0) {
                add("Review high-permission non-system apps (${sortedFlagged.first().appName}) in Android App Settings.")
            }
            if (isEmpty()) add("No critical permission risks detected among launcher-visible apps.")
        }

        val limitationNote = "Android OS sandboxing prevents third-party apps from inspecting private encrypted app traffic, kernel processes, or hidden system partitions without root. Audit covers visible launcher apps, declared permissions, device lock, ADB, network transport, and battery telemetry."

        val report = DeviceSecurityReport(
            overallRiskScore = finalRisk,
            riskLevel = riskLevel,
            securityPatch = securityPatch,
            isScreenLockSecure = isDeviceSecure,
            isAdbDebuggingEnabled = adbEnabled,
            networkStatus = networkStatus,
            batteryStatus = batteryStatus,
            auditedAppsCount = uniquePackages.size,
            flaggedApps = sortedFlagged,
            osLimitationsNote = limitationNote,
            recommendations = recommendations,
            scannedAtMillis = System.currentTimeMillis()
        )

        reportDao.insert(
            SecurityReportEntity(
                riskScore = finalRisk,
                riskLevel = riskLevel,
                summary = "Audited ${uniquePackages.size} apps • ${sortedFlagged.size} flagged • Patch $securityPatch",
                findingsDetails = recommendations.joinToString(" | "),
                scannedAtMillis = report.scannedAtMillis
            )
        )

        report
    }

    fun openAppPermissionReview(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openDeviceSecuritySettings() {
        val intent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun inspectNetworkSecurity(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return "Offline (No active network)"
        val caps = cm.getNetworkCapabilities(network) ?: return "Connected (Capabilities unknown)"
        val hasVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Network"
        }
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return buildString {
            append(transport)
            if (hasVpn) append(" + VPN Protected")
            append(if (validated) " (Validated)" else " (Unvalidated)")
        }
    }

    private fun inspectBatteryHealth(): String {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10.0
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val health = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val healthText = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "OVERHEATING"
            else -> "Normal"
        }
        return if (pct >= 0) "$pct% • ${"%.1f".format(tempC)}°C • Health: $healthText" else "Battery telemetry unavailable"
    }
}
