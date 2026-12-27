package com.example.voice

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AssistantSystemEvent {
    data class WakeWordDetected(
        val wakeWord: String,
        val heardText: String,
        val ownerRecognizedName: String? = null
    ) : AssistantSystemEvent
    data class IncomingCallEvent(val callerLabel: String, val isKnownContact: Boolean) : AssistantSystemEvent
    data object CallEndedEvent : AssistantSystemEvent
    data class NotificationArrived(val appName: String, val sender: String, val preview: String) : AssistantSystemEvent
    data class SharedTextImported(val text: String) : AssistantSystemEvent
    data class DeviceUnlockedEvent(val summarySpeech: String, val isUrgent: Boolean) : AssistantSystemEvent
    data object TriggerListenFromService : AssistantSystemEvent
}

data class BackgroundServiceStatus(
    val isRunning: Boolean = false,
    val isPausedForCall: Boolean = false,
    val isPausedForVideoOrMedia: Boolean = false,
    val statusDetail: String = "24/7 Offline Assistant ready",
    val osRestrictionNote: String? = null
)

object AssistantEventBus {
    private val _events = MutableSharedFlow<AssistantSystemEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<AssistantSystemEvent> = _events.asSharedFlow()

    private val _serviceStatus = MutableStateFlow(BackgroundServiceStatus())
    val serviceStatus: StateFlow<BackgroundServiceStatus> = _serviceStatus.asStateFlow()

    fun emitEvent(event: AssistantSystemEvent) {
        _events.tryEmit(event)
    }

    fun updateServiceStatus(status: BackgroundServiceStatus) {
        _serviceStatus.value = status
    }
}
