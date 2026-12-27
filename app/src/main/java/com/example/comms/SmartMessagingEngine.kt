package com.example.comms

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.ai.AiRepository

enum class MessagingAppTarget(val displayName: String, val packageName: String?) {
    WHATSAPP("WhatsApp", "com.whatsapp"),
    TELEGRAM("Telegram", "org.telegram.messenger"),
    GOOGLE_MESSAGES("Google Messages", "com.google.android.apps.messaging"),
    SMS("SMS", null),
    SHARE_CHOOSER("Share Sheet", null)
}

data class PendingMessageDraft(
    val contactName: String,
    val phoneNumber: String?,
    val targetApp: MessagingAppTarget,
    val replyTone: String,
    val messageBody: String,
    val contextUsed: String
)

class SmartMessagingEngine(
    private val context: Context,
    private val callingEngine: SmartCallingEngine,
    private val analysisEngine: MessageAnalysisEngine,
    private val aiRepository: AiRepository
) {
    fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun prepareDraft(
        contactQuery: String,
        targetApp: MessagingAppTarget,
        replyTone: String,
        userInstruction: String
    ): PendingMessageDraft {
        val contacts = callingEngine.searchContacts(contactQuery)
        val matchedContact = contacts.firstOrNull()
        val resolvedName = matchedContact?.displayName ?: contactQuery.trim().ifEmpty { "Friend" }

        val analyzed = analysisEngine.findAnalyzedContext(resolvedName)
        val aiDraft = aiRepository.draftMessageReply(
            contactName = resolvedName,
            replyTone = replyTone,
            contextSummary = analyzed?.topicSummary ?: "General check-in",
            unansweredQuestion = analyzed?.unansweredQuestion ?: "",
            userInstruction = userInstruction
        )

        return PendingMessageDraft(
            contactName = resolvedName,
            phoneNumber = matchedContact?.phoneNumber,
            targetApp = targetApp,
            replyTone = replyTone,
            messageBody = aiDraft.text,
            contextUsed = analyzed?.let { "Analyzed ${it.appName} context: ${it.topicSummary}" }
                ?: "No imported conversation history for $resolvedName (drafted from your prompt)"
        )
    }

    fun dispatchConfirmedDraft(draft: PendingMessageDraft): Pair<Boolean, String> {
        return when (draft.targetApp) {
            MessagingAppTarget.WHATSAPP -> {
                if (isPackageInstalled("com.whatsapp")) {
                    if (!draft.phoneNumber.isNullOrBlank()) {
                        val digits = draft.phoneNumber.filter { it.isDigit() }
                        val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(draft.messageBody)}")
                        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                            setPackage("com.whatsapp")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        launchSafely(intent, "WhatsApp opened with your prepared message for ${draft.contactName}.")
                    } else {
                        launchShareIntent(draft, "com.whatsapp", "WhatsApp")
                    }
                } else {
                    launchShareIntent(draft, null, "Share Sheet (WhatsApp not installed)")
                }
            }

            MessagingAppTarget.TELEGRAM -> {
                if (isPackageInstalled("org.telegram.messenger")) {
                    launchShareIntent(draft, "org.telegram.messenger", "Telegram")
                } else {
                    launchShareIntent(draft, null, "Share Sheet (Telegram not installed)")
                }
            }

            MessagingAppTarget.GOOGLE_MESSAGES, MessagingAppTarget.SMS -> {
                val number = draft.phoneNumber.orEmpty()
                val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("smsto:${Uri.encode(number)}")
                    putExtra("sms_body", draft.messageBody)
                    if (draft.targetApp == MessagingAppTarget.GOOGLE_MESSAGES && isPackageInstalled("com.google.android.apps.messaging")) {
                        setPackage("com.google.android.apps.messaging")
                    }
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafely(smsIntent, "Messaging app opened with draft for ${draft.contactName}. Tap Send to confirm.")
            }

            MessagingAppTarget.SHARE_CHOOSER -> launchShareIntent(draft, null, "Android Share Sheet")
        }
    }

    private fun launchShareIntent(
        draft: PendingMessageDraft,
        targetPkg: String?,
        label: String
    ): Pair<Boolean, String> {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, draft.messageBody)
            if (targetPkg != null) setPackage(targetPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val finalIntent = if (targetPkg == null) {
            Intent.createChooser(sendIntent, "Send message to ${draft.contactName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else sendIntent

        return launchSafely(finalIntent, "$label opened with your prepared message.")
    }

    private fun launchSafely(intent: Intent, successMessage: String): Pair<Boolean, String> {
        return runCatching {
            context.startActivity(intent)
            true to successMessage
        }.getOrElse {
            false to "Could not open target messaging app: ${it.localizedMessage}"
        }
    }
}
