package com.example.media

import android.content.Context
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build

data class ExternalMediaStatus(
    val isExternalAudioActive: Boolean,
    val isLikelyVideoOrMediaActive: Boolean,
    val detail: String
)

class MediaAwarenessManager(private val context: Context) {

    fun inspectPlaybackState(isLocalAiraPlayerPlaying: Boolean): ExternalMediaStatus {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val musicActive = audioManager.isMusicActive

        if (isLocalAiraPlayerPlaying) {
            return ExternalMediaStatus(
                isExternalAudioActive = false,
                isLikelyVideoOrMediaActive = false,
                detail = "Guardian Local Music Player active"
            )
        }

        if (!musicActive) {
            return ExternalMediaStatus(
                isExternalAudioActive = false,
                isLikelyVideoOrMediaActive = false,
                detail = "No active media playback detected"
            )
        }

        var usageDescription = "External audio/media is playing"
        var likelyMovieOrMedia = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val configs = audioManager.activePlaybackConfigurations
            val usages = configs.map { it.audioAttributes.usage }
            if (usages.any { it == android.media.AudioAttributes.USAGE_MEDIA }) {
                usageDescription = "External music or video player is active"
                likelyMovieOrMedia = true
            } else if (usages.any { it == android.media.AudioAttributes.USAGE_GAME }) {
                usageDescription = "Game audio active"
                likelyMovieOrMedia = true
            }
        }

        return ExternalMediaStatus(
            isExternalAudioActive = true,
            isLikelyVideoOrMediaActive = likelyMovieOrMedia,
            detail = usageDescription
        )
    }
}
