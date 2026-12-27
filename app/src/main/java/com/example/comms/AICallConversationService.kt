package com.example.comms

import android.telecom.Call
import android.telecom.InCallService
import android.telecom.VideoProfile
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class AiCallSessionState(
    val isCallActive: Boolean = false,
    val isAiAnswering: Boolean = false,
    val callerLabel: String = "",
    val aiDisclosureLine: String = "",
    val transcriptLog: List<String> = emptyList(),
    val transferRequestedToOwner: Boolean = false
)

object AiCallBridge {
    private val _session = MutableStateFlow(AiCallSessionState())
    val session: StateFlow<AiCallSessionState> = _session.asStateFlow()

    internal var currentCall: Call? = null

    internal fun updateSession(state: AiCallSessionState) {
        _session.value = state
    }

    fun handOverToOwner() {
        _session.value = _session.value.copy(
            isAiAnswering = false,
            transferRequestedToOwner = true,
            transcriptLog = _session.value.transcriptLog + "AI Assistant: Handing call back to owner now."
        )
    }

    fun disconnectActiveCall() {
        currentCall?.disconnect()
    }
}

class AICallConversationService : InCallService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_DISCONNECTED) {
                AiCallBridge.currentCall = null
                AiCallBridge.updateSession(AiCallSessionState())
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        AiCallBridge.currentCall = call
        call.registerCallback(callCallback)

        val handleNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val callingEngine = SmartCallingEngine(applicationContext)
        val callerName = callingEngine.resolveNameByNumber(handleNumber) ?: handleNumber.ifBlank { "Unknown Caller" }

        scope.launch {
            val prefs = SettingsDataStore(applicationContext).preferencesFlow.first()
            val rules = AppDatabase.getInstance(applicationContext).callAutoRuleDao().getEnabledOnce()
            val matchedRule = rules.firstOrNull { rule ->
                callerName.contains(rule.callerQuery, ignoreCase = true) ||
                    handleNumber.contains(rule.callerQuery, ignoreCase = true)
            }

            if (prefs.aiCallAutoAnswerEnabled && matchedRule != null && call.state == Call.STATE_RINGING) {
                val aiDisplay = prefs.aiName.trim().ifEmpty { "Guardian AI" }
                val disclosure = "Namaste $callerName, main $aiDisplay Assistant bol rahi hoon. Mere owner abhi busy hain — main aapka message note kar sakti hoon, par OTP, password ya financial jaankari share ya accept nahi karti."
                call.answer(VideoProfile.STATE_AUDIO_ONLY)
                AiCallBridge.updateSession(
                    AiCallSessionState(
                        isCallActive = true,
                        isAiAnswering = true,
                        callerLabel = callerName,
                        aiDisclosureLine = disclosure,
                        transcriptLog = listOf(
                            "Rule matched: \"${matchedRule.callerQuery}\"",
                            "$aiDisplay Identity Disclosed: $disclosure"
                        )
                    )
                )
            } else {
                AiCallBridge.updateSession(
                    AiCallSessionState(
                        isCallActive = true,
                        isAiAnswering = false,
                        callerLabel = callerName,
                        transcriptLog = listOf("Call active for $callerName (AI auto-answer rule not triggered)")
                    )
                )
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        AiCallBridge.currentCall = null
        AiCallBridge.updateSession(AiCallSessionState())
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
