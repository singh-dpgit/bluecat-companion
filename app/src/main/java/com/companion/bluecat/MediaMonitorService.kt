package com.companion.bluecat

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService

/**
 * Detects when a video app (YouTube, Netflix, VLC, Instagram, Chrome, etc.)
 * is actively playing media, notifying PetOverlayService to smoothly wave
 * bye-bye and walk off screen.
 */
class MediaMonitorService : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastPlaying = false

    private val videoPackages = setOf(
        "com.google.android.youtube",
        "com.google.android.apps.youtube.music",
        "com.netflix.mediaclient",
        "org.videolan.vlc",
        "com.mxtech.videoplayer.ad",
        "com.mxtech.videoplayer.pro",
        "com.instagram.android",
        "com.amazon.avod.thirdpartyclient",
        "in.startv.hotstar",
        "com.jio.media.jiobeats",
        "com.android.chrome"
    )

    private val pollRunnable = object : Runnable {
        override fun run() {
            checkPlayback()
            handler.postDelayed(this, 1500L)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        handler.post(pollRunnable)
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        super.onDestroy()
    }

    private fun checkPlayback() {
        try {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions: List<MediaController> = msm.getActiveSessions(
                ComponentName(this, MediaMonitorService::class.java)
            )
            val playingVideo = sessions.any { ctrl ->
                val state = ctrl.playbackState?.state
                state == PlaybackState.STATE_PLAYING && (
                    videoPackages.contains(ctrl.packageName) ||
                        ctrl.packageName.contains("video", ignoreCase = true) ||
                        ctrl.packageName.contains("player", ignoreCase = true)
                    )
            }
            if (playingVideo != lastPlaying) {
                lastPlaying = playingVideo
                val intent = Intent(PetOverlayService.ACTION_VIDEO_STATE).apply {
                    setPackage(packageName)
                    putExtra(PetOverlayService.EXTRA_VIDEO_PLAYING, playingVideo)
                }
                sendBroadcast(intent)
            }
        } catch (_: SecurityException) {
            // Permission not granted yet
        } catch (_: Exception) {
        }
    }
}
