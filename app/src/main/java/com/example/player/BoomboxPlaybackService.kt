package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState as PlatformPlaybackState
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.PlaybackState
import com.example.ui.components.artworkDrawableForKey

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
    private var mediaSession: MediaSession? = null
    private val artworkCache = mutableMapOf<Int, Bitmap>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initMediaSession()
    }

    private fun initMediaSession() {
        val openAppPendingIntent = createOpenAppPendingIntent()
        mediaSession = MediaSession(this, "BoomboxMediaSession").apply {
            setSessionActivity(openAppPendingIntent)
            setCallback(
                object : MediaSession.Callback() {
                    override fun onPlay() {
                        BoomboxPlayerRegistry.getExisting()?.resumePlayback()
                    }

                    override fun onPause() {
                        BoomboxPlayerRegistry.getExisting()?.pausePlayback()
                    }

                    override fun onSkipToNext() {
                        BoomboxPlayerRegistry.getExisting()?.skipNext()
                    }

                    override fun onSkipToPrevious() {
                        BoomboxPlayerRegistry.getExisting()?.skipPrevious()
                    }

                    override fun onSeekTo(pos: Long) {
                        BoomboxPlayerRegistry.getExisting()?.seekTo(pos)
                    }

                    override fun onStop() {
                        BoomboxPlayerRegistry.getExisting()?.pausePlayback()
                        stopAndDismiss()
                    }
                },
            )
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = BoomboxPlayerRegistry.getExisting()
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> player?.togglePlayPause()
            ACTION_SKIP_NEXT -> player?.skipNext()
            ACTION_SKIP_PREVIOUS -> player?.skipPrevious()
            ACTION_STOP -> {
                player?.pausePlayback()
                stopAndDismiss()
                return START_NOT_STICKY
            }
        }

        val state = player?.playbackState?.value
        val hasActiveMedia = state?.currentTrack != null || state?.activeDabStation != null
        val isPlaying = state?.isPlaying == true || state?.isBuffering == true
        val isLive = state?.isLiveStream == true

        if (!hasActiveMedia && !isPlaying) {
            stopAndDismiss()
            return START_NOT_STICKY
        }

        val activeTitle = when {
            isLive && state?.activeDabStation != null -> state.activeDabStation.name
            state?.currentTrack != null -> state.currentTrack.title
            else -> getString(R.string.app_name)
        }
        val activeSubtitle = when {
            isLive && state?.activeDabStation != null ->
                "LIVE DAB • ${state.activeDabStation.ensemble}"
            state?.currentTrack != null -> state.currentTrack.artist
            else -> getString(R.string.now_playing_label)
        }
        val activeAlbum = when {
            isLive && state?.activeDabStation != null -> state.activeDabStation.genre
            state?.currentTrack != null -> state.currentTrack.album
            else -> getString(R.string.app_name)
        }
        val artworkKey = when {
            isLive && state?.activeDabStation != null -> state.activeDabStation.artworkKey
            state?.currentTrack != null -> state.currentTrack.artworkKey
            else -> "midnight_synth"
        }
        val artworkBitmap = loadArtworkBitmap(artworkKey)

        updateMediaSession(
            state = state,
            title = activeTitle,
            artist = activeSubtitle,
            album = activeAlbum,
            artwork = artworkBitmap,
        )

        val notification = buildMediaNotification(
            title = activeTitle,
            subtitle = activeSubtitle,
            subText = if (isLive) "DAB+ Radio" else activeAlbum.takeIf { it.isNotBlank() },
            artwork = artworkBitmap,
            isPlaying = isPlaying,
        )

        if (isPlaying) {
            acquireLocks(needWifi = isLive)
            startForegroundCompat(notification)
        } else {
            releaseLocks()
            if (isForegroundStarted) {
                runCatching {
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                }
                isForegroundStarted = false
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, notification)
        }

        BoomboxQuickSettingsTileService.requestTileUpdate(this)
        return START_STICKY
    }

    private fun stopAndDismiss() {
        releaseLocks()
        mediaSession?.let { session ->
            val stoppedState = PlatformPlaybackState.Builder()
                .setState(PlatformPlaybackState.STATE_STOPPED, 0L, 0f)
                .setActions(PlatformPlaybackState.ACTION_PLAY or PlatformPlaybackState.ACTION_PLAY_PAUSE)
                .build()
            session.setPlaybackState(stoppedState)
            session.isActive = false
        }
        stopForegroundCompat()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIFICATION_ID)
        BoomboxQuickSettingsTileService.requestTileUpdate(this)
        stopSelf()
    }

    private fun updateMediaSession(
        state: PlaybackState?,
        title: String,
        artist: String,
        album: String,
        artwork: Bitmap?,
    ) {
        val session = mediaSession ?: return
        session.isActive = true

        val isLive = state?.isLiveStream == true
        val durationMs = if (isLive) -1L else (state?.durationMs ?: 0L).coerceAtLeast(0L)
        val metadataBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs)

        if (artwork != null) {
            metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
            metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artwork)
        }
        session.setMetadata(metadataBuilder.build())

        val platformState = when {
            state?.isBuffering == true -> PlatformPlaybackState.STATE_BUFFERING
            state?.isPlaying == true -> PlatformPlaybackState.STATE_PLAYING
            else -> PlatformPlaybackState.STATE_PAUSED
        }
        val position = if (isLive) {
            PlatformPlaybackState.PLAYBACK_POSITION_UNKNOWN
        } else {
            (state?.positionMs ?: 0L).coerceAtLeast(0L)
        }
        val speed = if (state?.isPlaying == true) (state.playbackSpeed).coerceIn(0.5f, 2.0f) else 0f

        var actions = PlatformPlaybackState.ACTION_PLAY or
            PlatformPlaybackState.ACTION_PAUSE or
            PlatformPlaybackState.ACTION_PLAY_PAUSE or
            PlatformPlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlatformPlaybackState.ACTION_SKIP_TO_NEXT or
            PlatformPlaybackState.ACTION_STOP

        if (!isLive && durationMs > 0L) {
            actions = actions or PlatformPlaybackState.ACTION_SEEK_TO
        }

        val playbackState = PlatformPlaybackState.Builder()
            .setState(platformState, position, speed)
            .setActions(actions)
            .build()
        session.setPlaybackState(playbackState)
    }

    private fun buildMediaNotification(
        title: String,
        subtitle: String,
        subText: String?,
        artwork: Bitmap?,
        isPlaying: Boolean,
    ): Notification {
        val contentPendingIntent = createOpenAppPendingIntent()
        val prevPendingIntent = serviceActionIntent(ACTION_SKIP_PREVIOUS, 101)
        val playPausePendingIntent = serviceActionIntent(ACTION_TOGGLE_PLAY_PAUSE, 102)
        val nextPendingIntent = serviceActionIntent(ACTION_SKIP_NEXT, 103)
        val stopPendingIntent = serviceActionIntent(ACTION_STOP, 104)

        val playPauseIcon = if (isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
        val playPauseLabel = if (isPlaying) {
            getString(R.string.notif_action_pause)
        } else {
            getString(R.string.notif_action_play)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            mediaStyle.setMediaSession(token)
        }

        builder
            .setSmallIcon(R.drawable.ic_notification_boombox)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(stopPendingIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setStyle(mediaStyle)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_notif_previous),
                    getString(R.string.notif_action_previous),
                    prevPendingIntent,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, playPauseIcon),
                    playPauseLabel,
                    playPausePendingIntent,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_notif_next),
                    getString(R.string.notif_action_next),
                    nextPendingIntent,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_notif_stop),
                    getString(R.string.notif_action_stop),
                    stopPendingIntent,
                ).build(),
            )

        if (!subText.isNullOrBlank()) {
            builder.setSubText(subText)
        }
        if (artwork != null) {
            builder.setLargeIcon(artwork)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setColorized(true)
        }

        return builder.build()
    }

    private fun loadArtworkBitmap(artworkKey: String): Bitmap? {
        val resId = artworkDrawableForKey(artworkKey)
        artworkCache[resId]?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 2
            }
            BitmapFactory.decodeResource(resources, resId, opts)?.also { bmp ->
                artworkCache[resId] = bmp
            }
        }.getOrNull()
    }

    private fun createOpenAppPendingIntent(): PendingIntent {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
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

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_playback_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_playback_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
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
        val isPlaying = BoomboxPlayerRegistry.getExisting()?.playbackState?.value?.isPlaying == true
        if (!isPlaying) {
            stopAndDismiss()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseLocks()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        artworkCache.clear()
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
            BoomboxQuickSettingsTileService.requestTileUpdate(context)
        }
    }
}
