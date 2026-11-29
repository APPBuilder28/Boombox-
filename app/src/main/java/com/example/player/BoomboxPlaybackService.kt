package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Process-scoped holder so BoomboxAudioPlayer survives Activity/ViewModel recreation
 * and continues uninterrupted background playback across local tracks and DAB radio.
 */
object BoomboxPlayerRegistry {
    @Volatile
    private var instance: BoomboxAudioPlayer? = null

    private var onTrackStartedCallback: ((String) -> Unit)? = null
    private var shouldStopAfterCurrentSongCallback: (() -> Boolean)? = null
    private var onStoppedAtEndOfSongCallback: (() -> Unit)? = null

    fun getOrCreate(
        context: Context,
        onTrackStarted: (String) -> Unit,
        shouldStopAfterCurrentSong: () -> Boolean,
        onStoppedAtEndOfSong: () -> Unit,
    ): BoomboxAudioPlayer {
        onTrackStartedCallback = onTrackStarted
        shouldStopAfterCurrentSongCallback = shouldStopAfterCurrentSong
        onStoppedAtEndOfSongCallback = onStoppedAtEndOfSong

        return instance ?: synchronized(this) {
            instance ?: BoomboxAudioPlayer(
                context = context.applicationContext,
                onTrackStarted = { trackId -> onTrackStartedCallback?.invoke(trackId) },
                shouldStopAfterCurrentSong = { shouldStopAfterCurrentSongCallback?.invoke() ?: false },
                onStoppedAtEndOfSong = { onStoppedAtEndOfSongCallback?.invoke() },
            ).also { instance = it }
        }
    }

    fun getExisting(): BoomboxAudioPlayer? = instance
}

class BoomboxPlaybackService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var isForegroundStarted: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = BoomboxPlayerRegistry.getExisting()
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> player?.togglePlayPause()
            ACTION_SKIP_NEXT -> player?.skipNext()
            ACTION_SKIP_PREVIOUS -> player?.skipPrevious()
            ACTION_STOP -> {
                player?.pausePlayback()
                releaseLocks()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val state = player?.playbackState?.value
        val activeTitle = when {
            state?.isLiveStream == true && state.activeDabStation != null -> state.activeDabStation.name
            state?.currentTrack != null -> state.currentTrack.title
            else -> "Boombox"
        }
        val activeSubtitle = when {
            state?.isLiveStream == true && state.activeDabStation != null ->
                "LIVE DAB • ${state.activeDabStation.ensemble}"
            state?.currentTrack != null -> state.currentTrack.artist
            else -> "Background audio ready"
        }
        val isPlaying = state?.isPlaying == true || state?.isBuffering == true
        val isLive = state?.isLiveStream == true

        if (isPlaying) {
            acquireLocks(needWifi = isLive)
            val notification = buildNotification(
                title = activeTitle,
                subtitle = activeSubtitle,
                isPlaying = true,
            )
            startForegroundCompat(notification)
        } else {
            releaseLocks()
            if (isForegroundStarted && (state?.currentTrack != null || state?.activeDabStation != null)) {
                val notification = buildNotification(
                    title = activeTitle,
                    subtitle = activeSubtitle,
                    isPlaying = false,
                )
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification)
            } else {
                stopForegroundCompat()
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
            isForegroundStarted = true
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        isForegroundStarted = false
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prevPendingIntent = serviceActionIntent(ACTION_SKIP_PREVIOUS, 101)
        val playPausePendingIntent = serviceActionIntent(ACTION_TOGGLE_PLAY_PAUSE, 102)
        val nextPendingIntent = serviceActionIntent(ACTION_SKIP_NEXT, 103)
        val stopPendingIntent = serviceActionIntent(ACTION_STOP, 104)

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(contentPendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPendingIntent)
            .addAction(playPauseIcon, playPauseLabel, playPausePendingIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
            .build()
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, BoomboxPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Boombox Playback",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Background playback controls for music and DAB radio"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun acquireLocks(needWifi: Boolean) {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Boombox::PlaybackWakeLock")
                wakeLock?.setReferenceCounted(false)
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L) // 4h safety cap
            }
        }
        if (needWifi) {
            runCatching {
                if (wifiLock == null) {
                    val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                    @Suppress("DEPRECATION")
                    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                    } else {
                        WifiManager.WIFI_MODE_FULL_HIGH_PERF
                    }
                    wifiLock = wm.createWifiLock(mode, "Boombox::DabWifiLock")
                    wifiLock?.setReferenceCounted(false)
                }
                if (wifiLock?.isHeld == false) {
                    wifiLock?.acquire()
                }
            }
        } else {
            runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing in background if actively playing; stop cleanly only if paused
        val isPlaying = BoomboxPlayerRegistry.getExisting()?.playbackState?.value?.isPlaying == true
        if (!isPlaying) {
            releaseLocks()
            stopForegroundCompat()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseLocks()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "boombox_playback_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_SYNC = "com.example.action.SYNC_PLAYBACK"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.TOGGLE_PLAY_PAUSE"
        const val ACTION_SKIP_NEXT = "com.example.action.SKIP_NEXT"
        const val ACTION_SKIP_PREVIOUS = "com.example.action.SKIP_PREVIOUS"
        const val ACTION_STOP = "com.example.action.STOP_PLAYBACK"

        fun syncService(context: Context, isPlaying: Boolean) {
            val intent = Intent(context, BoomboxPlaybackService::class.java).apply {
                action = ACTION_SYNC
            }
            runCatching {
                if (isPlaying) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }
}
