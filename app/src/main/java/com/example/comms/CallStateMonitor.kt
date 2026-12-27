package com.example.comms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.voice.AssistantEventBus
import com.example.voice.AssistantSystemEvent

class CallStateMonitor(
    private val context: Context,
    private val callingEngine: SmartCallingEngine
) {
    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private var lastState = TelephonyManager.CALL_STATE_IDLE
    private var announcedCurrentRing = false
    private var isRegistered = false

    private var telephonyCallback: TelephonyCallback? = null
    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null

    fun registerIfPermitted(): Boolean {
        if (isRegistered) return true
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return false
        }

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        handleCallState(state, null)
                    }
                }
                telephonyManager.registerTelephonyCallback(ContextCompat.getMainExecutor(context), cb)
                telephonyCallback = cb
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        handleCallState(state, phoneNumber)
                    }
                }
                @Suppress("DEPRECATION")
                telephonyManager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                legacyListener = listener
            }
            isRegistered = true
            true
        }.getOrDefault(false)
    }

    fun unregister() {
        if (!isRegistered) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                telephonyCallback?.let { telephonyManager.unregisterTelephonyCallback(it) }
            } else {
                @Suppress("DEPRECATION")
                legacyListener?.let { telephonyManager.listen(it, PhoneStateListener.LISTEN_NONE) }
            }
        }
        isRegistered = false
    }

    private fun handleCallState(state: Int, incomingNumber: String?) {
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                if (!announcedCurrentRing) {
                    announcedCurrentRing = true
                    val number = incomingNumber?.takeIf { it.isNotBlank() }
                    if (number != null) {
                        callingEngine.lastIncomingCallerNumber = number
                    }
                    val resolvedName = number?.let { callingEngine.resolveNameByNumber(it) }
                    if (resolvedName != null) {
                        callingEngine.lastIncomingCallerName = resolvedName
                    }
                    val label = resolvedName ?: "Unknown Caller"
                    AssistantEventBus.emitEvent(
                        AssistantSystemEvent.IncomingCallEvent(
                            callerLabel = label,
                            isKnownContact = resolvedName != null
                        )
                    )
                }
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                AssistantEventBus.emitEvent(
                    AssistantSystemEvent.IncomingCallEvent(
                        callerLabel = callingEngine.lastIncomingCallerName ?: "Active Call",
                        isKnownContact = callingEngine.lastIncomingCallerName != null
                    )
                )
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                if (lastState != TelephonyManager.CALL_STATE_IDLE) {
                    announcedCurrentRing = false
                    AssistantEventBus.emitEvent(AssistantSystemEvent.CallEndedEvent)
                }
            }
        }
        lastState = state
    }
}
