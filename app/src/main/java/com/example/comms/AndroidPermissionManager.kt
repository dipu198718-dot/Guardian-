package com.example.comms

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val purpose: String,
    val isGranted: Boolean,
    val runtimePermission: String? = null,
    val isSpecialSystemSetting: Boolean = false
)

class AndroidPermissionManager(private val context: Context) {

    fun getRuntimePermissionsToRequest(): List<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.READ_PHONE_STATE)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.READ_MEDIA_AUDIO)
            add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun getAllPermissionStatuses(): List<PermissionStatusItem> {
        val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        return buildList {
            add(
                PermissionStatusItem(
                    id = "mic",
                    title = "Microphone",
                    purpose = "Voice commands, Hindi/Hinglish speech recognition, and wake word listening.",
                    isGranted = isGranted(Manifest.permission.RECORD_AUDIO),
                    runtimePermission = Manifest.permission.RECORD_AUDIO
                )
            )
            add(
                PermissionStatusItem(
                    id = "audio",
                    title = "Device Music & Audio",
                    purpose = "Scan and play only the MP3/WAV/AAC/FLAC songs already saved on your phone.",
                    isGranted = isGranted(audioPerm),
                    runtimePermission = audioPerm
                )
            )
            add(
                PermissionStatusItem(
                    id = "contacts",
                    title = "Contacts",
                    purpose = "Find people by name when you ask your AI to call or draft a message.",
                    isGranted = isGranted(Manifest.permission.READ_CONTACTS),
                    runtimePermission = Manifest.permission.READ_CONTACTS
                )
            )
            add(
                PermissionStatusItem(
                    id = "call",
                    title = "Direct Calling (ACTION_CALL)",
                    purpose = "Place calls after your confirmation (falls back to Dialer if denied).",
                    isGranted = isGranted(Manifest.permission.CALL_PHONE),
                    runtimePermission = Manifest.permission.CALL_PHONE
                )
            )
            add(
                PermissionStatusItem(
                    id = "phone_state",
                    title = "Call Announcements & Sleep Mode",
                    purpose = "Announce incoming caller name once and pause listening during calls.",
                    isGranted = isGranted(Manifest.permission.READ_PHONE_STATE),
                    runtimePermission = Manifest.permission.READ_PHONE_STATE
                )
            )
            add(
                PermissionStatusItem(
                    id = "location",
                    title = "Approximate Location",
                    purpose = "Fetch local weather forecast and cache it for offline use.",
                    isGranted = isGranted(Manifest.permission.ACCESS_COARSE_LOCATION) ||
                        isGranted(Manifest.permission.ACCESS_FINE_LOCATION),
                    runtimePermission = Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PermissionStatusItem(
                        id = "notifications",
                        title = "Post Notifications",
                        purpose = "Show persistent foreground assistant & offline music controls.",
                        isGranted = isGranted(Manifest.permission.POST_NOTIFICATIONS),
                        runtimePermission = Manifest.permission.POST_NOTIFICATIONS
                    )
                )
            }
            add(
                PermissionStatusItem(
                    id = "notif_listener",
                    title = "Notification Access",
                    purpose = "Announce only the app name when a message arrives; never reads content unless asked.",
                    isGranted = isNotificationListenerEnabled(),
                    isSpecialSystemSetting = true
                )
            )
            add(
                PermissionStatusItem(
                    id = "write_settings",
                    title = "Modify System Settings (Brightness)",
                    purpose = "Adjust screen brightness directly via voice commands.",
                    isGranted = Settings.System.canWrite(context),
                    isSpecialSystemSetting = true
                )
            )
            add(
                PermissionStatusItem(
                    id = "battery",
                    title = "Unrestricted Battery Usage",
                    purpose = "Help Android keep background assistant active under OEM battery rules.",
                    isGranted = isIgnoringBatteryOptimizations(),
                    isSpecialSystemSetting = true
                )
            )
            add(
                PermissionStatusItem(
                    id = "dialer_role",
                    title = "Default Dialer Role (AI Call Mode)",
                    purpose = "Required by Android OS for InCallService AI Call Conversation mode.",
                    isGranted = isDefaultDialerRoleHeld(),
                    isSpecialSystemSetting = true
                )
            )
        }
    }

    fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun isNotificationListenerEnabled(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isDefaultDialerRoleHeld(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        } else {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            tm.defaultDialerPackage == context.packageName
        }
    }

    fun createSpecialSettingsIntent(id: String): Intent? {
        return when (id) {
            "notif_listener" -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            "write_settings" -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            "battery" -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            "dialer_role" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val rm = context.getSystemService(RoleManager::class.java)
                    if (rm?.isRoleAvailable(RoleManager.ROLE_DIALER) == true) {
                        rm.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                    } else null
                } else {
                    Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                        putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
                    }
                }
            }
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
    }
}
