package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricPrompt
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.example.data.local.VoiceProfileDao
import com.example.data.local.VoiceProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sqrt

data class VoiceMatchResult(
    val isMatch: Boolean,
    val similarityPercent: Int,
    val measuredPitchHz: Float,
    val detail: String
)

class OwnerVoiceProfileManager(
    private val context: Context,
    private val voiceProfileDao: VoiceProfileDao
) {
    val enrolledProfile: Flow<VoiceProfileEntity?> = voiceProfileDao.observeProfile()

    fun isDeviceCredentialSecure(): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return km.isDeviceSecure
    }

    suspend fun enrollOwnerVoice(ownerName: String): Result<VoiceProfileEntity> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return@withContext Result.failure(SecurityException("Microphone permission required for voice enrollment."))
        }
        val features = captureAcousticSample(durationMs = 2400L)
            ?: return@withContext Result.failure(IllegalStateException("Could not read microphone audio for enrollment."))

        val entity = VoiceProfileEntity(
            id = 1,
            ownerName = ownerName.trim().ifEmpty { "Owner" },
            avgPitchHz = features.first,
            rmsEnergy = features.second,
            zeroCrossingRate = features.third,
            enrolledAtMillis = System.currentTimeMillis()
        )
        voiceProfileDao.upsert(entity)
        Result.success(entity)
    }

    suspend fun verifyLiveVoiceSample(): VoiceMatchResult = withContext(Dispatchers.IO) {
        val stored = voiceProfileDao.getProfileOnce()
            ?: return@withContext VoiceMatchResult(
                isMatch = false,
                similarityPercent = 0,
                measuredPitchHz = 0f,
                detail = "No owner voice profile enrolled yet."
            )
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return@withContext VoiceMatchResult(false, 0, 0f, "Microphone permission missing.")
        }
        val sample = captureAcousticSample(durationMs = 1800L)
            ?: return@withContext VoiceMatchResult(false, 0, 0f, "No audible voice captured.")

        val pitchDiff = abs(sample.first - stored.avgPitchHz)
        val zcrDiff = abs(sample.third - stored.zeroCrossingRate)
        val pitchScore = (1f - (pitchDiff / 120f)).coerceIn(0f, 1f)
        val zcrScore = (1f - (zcrDiff / 0.15f)).coerceIn(0f, 1f)
        val combined = ((pitchScore * 0.65f + zcrScore * 0.35f) * 100f).toInt().coerceIn(0, 100)
        val matched = combined >= 65

        VoiceMatchResult(
            isMatch = matched,
            similarityPercent = combined,
            measuredPitchHz = sample.first,
            detail = if (matched) {
                "Voice matched ${stored.ownerName} ($combined% confidence). Note: Voice Match is an extra layer; Biometric/PIN remains primary auth."
            } else {
                "Voice differed from ${stored.ownerName}'s profile ($combined%). Use PIN or Biometric for sensitive actions."
            }
        )
    }

    fun matchRawSamplesAgainstStored(
        samples: List<Short>,
        sampleRate: Int,
        stored: VoiceProfileEntity
    ): VoiceMatchResult {
        if (samples.size < 1024) {
            return VoiceMatchResult(false, 0, 0f, "Sample too short")
        }
        var sumSq = 0.0
        var zeroCrossings = 0
        for (i in 1 until samples.size) {
            val s = samples[i].toDouble()
            sumSq += s * s
            if ((samples[i - 1] >= 0 && samples[i] < 0) || (samples[i - 1] < 0 && samples[i] >= 0)) {
                zeroCrossings++
            }
        }
        val rms = sqrt(sumSq / samples.size).toFloat()
        if (rms < 80f) return VoiceMatchResult(false, 0, 0f, "Silence")
        val zcr = zeroCrossings.toFloat() / samples.size.toFloat()
        val pitchHz = estimatePitchAutocorrelation(samples, sampleRate)

        val pitchDiff = abs(pitchHz - stored.avgPitchHz)
        val zcrDiff = abs(zcr - stored.zeroCrossingRate)
        val pitchScore = (1f - (pitchDiff / 120f)).coerceIn(0f, 1f)
        val zcrScore = (1f - (zcrDiff / 0.15f)).coerceIn(0f, 1f)
        val combined = ((pitchScore * 0.65f + zcrScore * 0.35f) * 100f).toInt().coerceIn(0, 100)
        val matched = combined >= 62
        return VoiceMatchResult(
            isMatch = matched,
            similarityPercent = combined,
            measuredPitchHz = pitchHz,
            detail = if (matched) "Owner ${stored.ownerName} recognized ($combined%)" else "Unrecognized voice ($combined%)"
        )
    }

    suspend fun deleteVoiceProfile() {
        voiceProfileDao.clear()
    }

    fun requestBiometricOrPin(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isDeviceCredentialSecure()) {
            val executor = ContextCompat.getMainExecutor(context)
            val promptBuilder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                promptBuilder.setAllowedAuthenticators(
                    android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                promptBuilder.setDeviceCredentialAllowed(true)
            } else {
                promptBuilder.setNegativeButton("Cancel", executor) { _, _ ->
                    onFailure("Authentication cancelled")
                }
            }
            promptBuilder.build().authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onFailure(errString?.toString() ?: "Authentication cancelled")
                    }

                    override fun onAuthenticationFailed() {
                        onFailure("Authentication failed. Try again.")
                    }
                }
            )
        } else {
            onFailure("Device lock screen / Biometric is not configured on this device.")
        }
    }

    @SuppressLint("MissingPermission")
    private fun captureAcousticSample(durationMs: Long): Triple<Float, Float, Float>? {
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return null
        }

        val totalSamplesTarget = ((sampleRate * durationMs) / 1000L).toInt()
        val buffer = ShortArray(1024)
        val collected = ArrayList<Short>(totalSamplesTarget)

        return try {
            recorder.startRecording()
            while (collected.size < totalSamplesTarget) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    for (i in 0 until read) {
                        collected.add(buffer[i])
                    }
                } else {
                    break
                }
            }
            if (collected.size < 1024) return null

            var sumSq = 0.0
            var zeroCrossings = 0
            for (i in 1 until collected.size) {
                val s = collected[i].toDouble()
                sumSq += s * s
                if ((collected[i - 1] >= 0 && collected[i] < 0) || (collected[i - 1] < 0 && collected[i] >= 0)) {
                    zeroCrossings++
                }
            }
            val rms = sqrt(sumSq / collected.size).toFloat()
            if (rms < 80f) return null // silence
            val zcr = zeroCrossings.toFloat() / collected.size.toFloat()
            // Estimate fundamental frequency roughly via autocorrelation over 80..350 Hz
            val pitchHz = estimatePitchAutocorrelation(collected, sampleRate)
            Triple(pitchHz, rms, zcr)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }
    }

    private fun estimatePitchAutocorrelation(samples: List<Short>, sampleRate: Int): Float {
        val windowSize = minOf(2048, samples.size)
        val minLag = sampleRate / 340
        val maxLag = sampleRate / 75
        var bestLag = minLag
        var bestCorr = Double.MIN_VALUE

        for (lag in minLag..minOf(maxLag, windowSize / 2)) {
            var corr = 0.0
            for (i in 0 until windowSize - lag) {
                corr += samples[i].toDouble() * samples[i + lag].toDouble()
            }
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
        }
        return (sampleRate.toFloat() / bestLag.toFloat()).coerceIn(75f, 340f)
    }
}
