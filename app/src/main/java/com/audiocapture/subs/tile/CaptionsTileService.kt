package com.audiocapture.subs.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.audiocapture.subs.MainActivity
import com.audiocapture.subs.R
import com.audiocapture.subs.capture.AudioCaptureService

/** Quick Settings tile that starts or stops live subtitles without opening the app. */
class CaptionsTileService : TileService() {

    override fun onStartListening() {
        val tile = qsTile ?: return
        val running = AudioCaptureService.running.value
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        tile.subtitle = getString(
            when {
                !running -> R.string.tile_off
                AudioCaptureService.paused.value -> R.string.status_paused
                else -> R.string.tile_on
            }
        )
        tile.updateTile()
    }

    override fun onClick() {
        if (AudioCaptureService.running.value) {
            startService(AudioCaptureService.stopIntent(this))
            return
        }
        // Starting needs the screen-capture consent dialog, which only an activity can show.
        val intent = Intent(this, MainActivity::class.java)
            .setAction(MainActivity.ACTION_START_CAPTURE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            startActivityAndCollapseLegacy(intent)
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun startActivityAndCollapseLegacy(intent: Intent) = startActivityAndCollapse(intent)
}
