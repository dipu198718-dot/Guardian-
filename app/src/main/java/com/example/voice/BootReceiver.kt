package com.example.voice

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = SettingsDataStore(context.applicationContext).preferencesFlow.first()
                if (prefs.backgroundServiceEnabled) {
                    // On Android 14+, microphone FGS cannot reliably auto-start from BOOT_COMPLETED without user interaction.
                    // Try below API 34 if permitted; otherwise show a one-tap resume notification honestly.
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        runCatching { BackgroundAssistantService.start(context) }
                            .onFailure { postResumeNotification(context, prefs.wakeWord) }
                    } else {
                        postResumeNotification(context, prefs.wakeWord)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postResumeNotification(context: Context, wakeWord: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val channelId = "aira_boot_ready"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "Guardian Quick Resume",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val launchIntent = PendingIntent.getActivity(
            context,
            101,
            Intent(context, MainActivity::class.java).apply {
                putExtra("resume_assistant", true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Guardian ready after restart")
            .setContentText("Android requires 1 tap after reboot to reactivate mic wake word (\"$wakeWord\").")
            .setContentIntent(launchIntent)
            .setAutoCancel(true)
            .build()
        nm.notify(4109, notification)
    }
}
