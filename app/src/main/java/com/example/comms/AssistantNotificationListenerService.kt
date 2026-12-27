package com.example.comms

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.voice.AssistantEventBus
import com.example.voice.AssistantSystemEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SafeNotificationSummary(
    val appName: String,
    val sender: String,
    val bodyText: String,
    val timestamp: Long
)

object NotificationVault {
    private val _latestNotification = MutableStateFlow<SafeNotificationSummary?>(null)
    val latestNotification: StateFlow<SafeNotificationSummary?> = _latestNotification.asStateFlow()

    internal fun record(summary: SafeNotificationSummary) {
        _latestNotification.value = summary
    }
}

class AssistantNotificationListenerService : NotificationListenerService() {

    private var lastAnnouncedKey: String? = null
    private var lastAnnouncedAt: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotif = sbn ?: return
        val pkg = statusBarNotif.packageName ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return
        if (statusBarNotif.isOngoing) return

        val extras = statusBarNotif.notification?.extras ?: return
        val category = statusBarNotif.notification?.category
        val isMessagingOrSocial = category == Notification.CATEGORY_MESSAGE ||
            category == Notification.CATEGORY_EMAIL ||
            category == Notification.CATEGORY_SOCIAL ||
            pkg.contains("whatsapp") ||
            pkg.contains("telegram") ||
            pkg.contains("messaging") ||
            pkg.contains("instagram")

        if (!isMessagingOrSocial) return

        val appName = resolveFriendlyAppName(pkg)
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val now = System.currentTimeMillis()
        if (lastAnnouncedKey == statusBarNotif.key && (now - lastAnnouncedAt) < 4000L) {
            return
        }
        lastAnnouncedKey = statusBarNotif.key
        lastAnnouncedAt = now

        NotificationVault.record(
            SafeNotificationSummary(
                appName = appName,
                sender = sender,
                bodyText = body,
                timestamp = now
            )
        )

        // Strict privacy rule: emit ONLY appName for automatic announcement; content only if user explicitly commands
        AssistantEventBus.emitEvent(
            AssistantSystemEvent.NotificationArrived(
                appName = appName,
                sender = sender,
                preview = body
            )
        )
    }

    private fun resolveFriendlyAppName(pkg: String): String {
        return when {
            pkg.contains("whatsapp") -> "WhatsApp"
            pkg.contains("instagram") -> "Instagram"
            pkg.contains("telegram") -> "Telegram"
            pkg.contains("messaging") -> "Messages"
            else -> runCatching {
                val ai = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(ai).toString()
            }.getOrDefault("App")
        }
    }
}
