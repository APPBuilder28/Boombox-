package com.example.player

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.R

/**
 * Quick Settings Tile in the Android notification pull-down panel so users can see
 * the currently playing track or DAB station and toggle play/pause with a single tap.
 */
class BoomboxQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val player = BoomboxPlayerRegistry.getExisting()
        val state = player?.playbackState?.value
        val hasMedia = state?.currentTrack != null || state?.activeDabStation != null

        if (player != null && hasMedia) {
            player.togglePlayPause()
            refreshTile()
        } else {
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(
                    this,
                    201,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                runCatching { startActivityAndCollapse(pi) }
            } else {
                @Suppress("DEPRECATION")
                runCatching { startActivityAndCollapse(launchIntent) }
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val state = BoomboxPlayerRegistry.getExisting()?.playbackState?.value
        val isPlaying = state?.isPlaying == true || state?.isBuffering == true
        val activeTitle = when {
            state?.isLiveStream == true && state.activeDabStation != null -> state.activeDabStation.name
            state?.currentTrack != null -> state.currentTrack.title
            else -> null
        }

        tile.icon = Icon.createWithResource(
            this,
            if (isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notification_boombox,
        )
        tile.label = activeTitle ?: getString(R.string.qs_tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                isPlaying -> getString(R.string.notif_action_pause)
                activeTitle != null -> getString(R.string.qs_tile_subtitle_paused)
                else -> getString(R.string.qs_tile_subtitle_idle)
            }
        }
        tile.state = when {
            isPlaying -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, BoomboxQuickSettingsTileService::class.java),
                )
            }
        }
    }
}
