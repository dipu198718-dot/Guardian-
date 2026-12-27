package com.example.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MusicPlaybackState(
    val currentSong: LocalSong? = null,
    val queue: List<LocalSong> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val statusNote: String = "Offline Local Player Ready"
)

object MusicPlaybackBus {
    private val _state = MutableStateFlow(MusicPlaybackState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    var queueSongs: List<LocalSong> = emptyList()
    var activeIndex: Int = -1

    internal fun publish(state: MusicPlaybackState) {
        _state.value = state
    }
}

class MusicPlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_QUEUE -> {
                val index = intent.getIntExtra(EXTRA_INDEX, 0)
                playAtIndex(index)
            }
            ACTION_PAUSE -> pausePlayback()
            ACTION_RESUME -> resumePlayback()
            ACTION_TOGGLE -> {
                if (mediaPlayer?.isPlaying == true) pausePlayback() else resumePlayback()
            }
            ACTION_NEXT -> playNext()
            ACTION_PREV -> playPrevious()
            ACTION_STOP -> stopPlaybackService()
        }
        return START_NOT_STICKY
    }

    private fun playAtIndex(index: Int) {
        val queue = MusicPlaybackBus.queueSongs
        if (queue.isEmpty() || index !in queue.indices) {
            stopPlaybackService()
            return
        }
        MusicPlaybackBus.activeIndex = index
        val song = queue[index]

        releasePlayer()
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            setDataSource(applicationContext, song.contentUri)
            setOnPreparedListener { mp ->
                mp.start()
                startForegroundWithNotification(song, isPlaying = true)
                MusicPlaybackBus.publish(
                    MusicPlaybackState(
                        currentSong = song,
                        queue = queue,
                        currentIndex = index,
                        isPlaying = true,
                        positionMs = 0L,
                        durationMs = mp.duration.toLong().coerceAtLeast(song.durationMs),
                        statusNote = "Playing locally (Offline)"
                    )
                )
                startProgressTicker()
            }
            setOnCompletionListener {
                playNext()
            }
            setOnErrorListener { _, _, _ ->
                MusicPlaybackBus.publish(
                    MusicPlaybackBus.state.value.copy(
                        isPlaying = false,
                        statusNote = "Unable to decode ${song.title}"
                    )
                )
                true
            }
        }
        mediaPlayer = player
        runCatching { player.prepareAsync() }
            .onFailure {
                MusicPlaybackBus.publish(
                    MusicPlaybackState(
                        currentSong = song,
                        queue = queue,
                        currentIndex = index,
                        isPlaying = false,
                        statusNote = "Failed to open local file: ${it.localizedMessage}"
                    )
                )
            }
    }

    private fun pausePlayback() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        }
        val current = MusicPlaybackBus.state.value.currentSong
        if (current != null) {
            startForegroundWithNotification(current, isPlaying = false)
        }
        MusicPlaybackBus.publish(
            MusicPlaybackBus.state.value.copy(
                isPlaying = false,
                positionMs = player.currentPosition.toLong(),
                statusNote = "Paused"
            )
        )
    }

    private fun resumePlayback() {
        val player = mediaPlayer
        val current = MusicPlaybackBus.state.value.currentSong
        if (player != null && current != null) {
            player.start()
            startForegroundWithNotification(current, isPlaying = true)
            MusicPlaybackBus.publish(
                MusicPlaybackBus.state.value.copy(
                    isPlaying = true,
                    statusNote = "Playing locally (Offline)"
                )
            )
        } else if (MusicPlaybackBus.queueSongs.isNotEmpty()) {
            playAtIndex(MusicPlaybackBus.activeIndex.coerceAtLeast(0))
        }
    }

    private fun playNext() {
        val queue = MusicPlaybackBus.queueSongs
        if (queue.isEmpty()) return
        val next = (MusicPlaybackBus.activeIndex + 1) % queue.size
        playAtIndex(next)
    }

    private fun playPrevious() {
        val queue = MusicPlaybackBus.queueSongs
        if (queue.isEmpty()) return
        val prev = if (MusicPlaybackBus.activeIndex - 1 < 0) queue.lastIndex else MusicPlaybackBus.activeIndex - 1
        playAtIndex(prev)
    }

    private fun stopPlaybackService() {
        progressJob?.cancel()
        releasePlayer()
        MusicPlaybackBus.publish(MusicPlaybackState(statusNote = "Music stopped"))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && player.isPlaying) {
                    MusicPlaybackBus.publish(
                        MusicPlaybackBus.state.value.copy(
                            positionMs = player.currentPosition.toLong(),
                            durationMs = player.duration.toLong().coerceAtLeast(1L)
                        )
                    )
                }
                delay(500L)
            }
        }
    }

    private fun releasePlayer() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun startForegroundWithNotification(song: LocalSong, isPlaying: Boolean) {
        val notification = buildNotification(song, isPlaying)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(song: LocalSong, isPlaying: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val prevIntent = PendingIntent.getService(
            this, 11, Intent(this, MusicPlaybackService::class.java).setAction(ACTION_PREV),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getService(
            this, 12, Intent(this, MusicPlaybackService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val nextIntent = PendingIntent.getService(
            this, 13, Intent(this, MusicPlaybackService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(song.title)
            .setContentText("${song.artist} • Offline Local Music")
            .setOngoing(isPlaying)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                toggleIntent
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Guardian Local Music Player",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        progressJob?.cancel()
        releasePlayer()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "aira_local_music"
        private const val NOTIFICATION_ID = 4202
        const val ACTION_PLAY_QUEUE = "com.example.music.PLAY_QUEUE"
        const val ACTION_PAUSE = "com.example.music.PAUSE"
        const val ACTION_RESUME = "com.example.music.RESUME"
        const val ACTION_TOGGLE = "com.example.music.TOGGLE"
        const val ACTION_NEXT = "com.example.music.NEXT"
        const val ACTION_PREV = "com.example.music.PREV"
        const val ACTION_STOP = "com.example.music.STOP"
        const val EXTRA_INDEX = "extra_index"

        fun playQueue(context: Context, songs: List<LocalSong>, startIndex: Int = 0) {
            MusicPlaybackBus.queueSongs = songs
            MusicPlaybackBus.activeIndex = startIndex
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                action = ACTION_PLAY_QUEUE
                putExtra(EXTRA_INDEX, startIndex)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, MusicPlaybackService::class.java).setAction(action)
            context.startService(intent)
        }
    }
}
