package com.example.control

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ControlActionResult(
    val success: Boolean,
    val message: String,
    val requiresSpecialPermissionIntent: Intent? = null,
    val requestsScreenshotConsent: Boolean = false
)

class DeviceControlEngine(private val context: Context) {

    private var isTorchOn = false

    fun adjustVolume(percent: Int? = null, deltaSteps: Int = 0): ControlActionResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)

        val target = when {
            percent != null -> ((percent.coerceIn(0, 100) / 100f) * maxVol).toInt().coerceIn(0, maxVol)
            deltaSteps > 0 -> (current + deltaSteps).coerceAtMost(maxVol)
            deltaSteps < 0 -> (current + deltaSteps).coerceAtLeast(0)
            else -> current
        }

        return runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
            val newPct = ((target.toFloat() / maxVol.toFloat()) * 100f).toInt()
            ControlActionResult(true, "Media volume $newPct% par set kar diya hai.")
        }.getOrElse {
            ControlActionResult(false, "Volume change nahi ho paya: ${it.localizedMessage}")
        }
    }

    fun setBrightnessPercent(percent: Int): ControlActionResult {
        val clamped = percent.coerceIn(5, 100)
        if (!Settings.System.canWrite(context)) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return ControlActionResult(
                success = false,
                message = "Brightness badalne ke liye Android 'Modify System Settings' permission chahiye. Settings khol rahi hoon.",
                requiresSpecialPermissionIntent = intent
            )
        }

        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val value = ((clamped / 100f) * 255f).toInt().coerceIn(10, 255)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            ControlActionResult(true, "Screen brightness $clamped% set kar di hai.")
        }.getOrElse {
            ControlActionResult(false, "Brightness set nahi ho payi: ${it.localizedMessage}")
        }
    }

    fun setFlashlight(turnOn: Boolean): ControlActionResult {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return runCatching {
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ControlActionResult(false, "Is device par camera flashlight hardware nahi mila.")

            cm.setTorchMode(cameraId, turnOn)
            isTorchOn = turnOn
            ControlActionResult(
                true,
                if (turnOn) "Flashlight ON kar di hai." else "Flashlight OFF kar di hai."
            )
        }.getOrElse {
            ControlActionResult(false, "Flashlight control nahi ho paya: ${it.localizedMessage}")
        }
    }

    fun openWifiSettings(): ControlActionResult {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return startSettingsSafely(intent, "Wi-Fi control panel khol diya hai (Android direct toggle restrict karta hai).")
    }

    fun openHotspotSettings(): ControlActionResult {
        val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSettingsSafely(intent, "Hotspot & Network settings khol di hain.")
    }

    fun openBluetoothSettings(): ControlActionResult {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSettingsSafely(intent, "Bluetooth settings khol di hain.")
    }

    fun openMainSettings(): ControlActionResult {
        val intent = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSettingsSafely(intent, "Phone Settings khol di hain.")
    }

    fun openAppByName(appNameQuery: String): ControlActionResult {
        val q = appNameQuery.trim().lowercase()
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val match = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label == q || label.contains(q)
        } ?: return ControlActionResult(false, "\"$appNameQuery\" naam ka app device par nahi mila.")

        val pkg = match.activityInfo.packageName
        val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return ControlActionResult(false, "${match.loadLabel(pm)} launch nahi ho paya.")

        return runCatching {
            context.startActivity(launchIntent)
            ControlActionResult(true, "${match.loadLabel(pm)} khol diya hai.")
        }.getOrElse {
            ControlActionResult(false, "App launch fail hua: ${it.localizedMessage}")
        }
    }

    fun setAlarm(hour24: Int, minute: Int, label: String = "Guardian Alarm"): ControlActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour24.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ControlActionResult(
                true,
                "Subah/Shaam %02d:%02d ka alarm set karne ke liye Clock app khol diya hai.".format(hour24, minute)
            )
        }.getOrElse {
            ControlActionResult(false, "Alarm app nahi mil paya: ${it.localizedMessage}")
        }
    }

    fun setTimer(seconds: Int, label: String = "Guardian Timer"): ControlActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(10))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            val mins = seconds / 60
            val rem = seconds % 60
            ControlActionResult(true, "${mins}m ${rem}s ka timer start karne ke liye Clock khol diya hai.")
        }.getOrElse {
            ControlActionResult(false, "Timer set nahi ho paya: ${it.localizedMessage}")
        }
    }

    fun getBatteryReport(): String {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return if (pct >= 0) {
            "Abhi phone ki battery $pct% hai${if (charging) " aur charging chal rahi hai" else ""}."
        } else {
            "Battery status abhi read nahi ho paya."
        }
    }

    fun getDateTimeReport(): String {
        val now = Date()
        val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(now)
        return "Abhi time $timeStr hai, aur aaj $dateStr hai."
    }

    fun requestScreenshotWithConsent(): ControlActionResult {
        return ControlActionResult(
            success = true,
            message = "Screenshot lene ke liye Android system permission popup dikha rahi hoon.",
            requestsScreenshotConsent = true
        )
    }

    private fun startSettingsSafely(intent: Intent, successText: String): ControlActionResult {
        return runCatching {
            context.startActivity(intent)
            ControlActionResult(true, successText)
        }.getOrElse {
            ControlActionResult(false, "Settings panel open nahi ho paya: ${it.localizedMessage}")
        }
    }
}
