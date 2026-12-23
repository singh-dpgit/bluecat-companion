package com.companion.bluecat

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService

/**
 * Universal video playback watcher:
 * Detects YouTube, Shorts, Google Photos (Gallery), MX Player, VLC, PlayIt,
 * Instagram Reels, Netflix, Hotstar, Chrome, Telegram, WhatsApp & more!
 * Also uses AudioManager.isMusicActive fallback (ignoring pure music apps)
 * with smooth stop-debounce so BlueCat ALWAYS comes back when you exit or browse.
 */
class MediaMonitorService : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastReportedPlaying = false
    private var stoppedTicks = 0

    private val musicOnlyPackages = setOf(
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.apple.android.music",
        "com.amazon.mp3",
        "com.jio.media.jiobeats",
        "com.gaana",
        "com.bsbportal.music",
        "com.soundcloud.android"
    )

    private val knownVideoPackages = setOf(
        "com.google.android.youtube",
        "com.google.android.apps.photos",
        "com.netflix.mediaclient",
        "org.videolan.vlc",
        "com.mxtech.videoplayer.ad",
        "com.mxtech.videoplayer.pro",
        "com.playit.videoplayer",
        "com.instagram.android",
        "com.amazon.avod.thirdpartyclient",
        "in.startv.hotstar",
        "com.android.chrome",
        "org.telegram.messenger",
        "com.whatsapp",
        "com.facebook.katana",
        "com.zhiliaoapp.musically",
        "com.snapchat.android"
    )

    private val pollRunnable = object : Runnable {
        override fun run() {
            checkPlayback()
            handler.postDelayed(this, 1000L)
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
        var isPlayingVideo = false
        var isPlayingMusicOnly = false

        try {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions: List<MediaController> = msm.getActiveSessions(
                ComponentName(this, MediaMonitorService::class.java)
            )
            for (ctrl in sessions) {
                val st = ctrl.playbackState?.state ?: continue
                if (st == PlaybackState.STATE_PLAYING) {
                    val pkg = ctrl.packageName.lowercase()
                    if (musicOnlyPackages.contains(pkg)) {
                        isPlayingMusicOnly = true
                    } else if (
                        knownVideoPackages.contains(pkg) ||
                        pkg.contains("video") ||
                        pkg.contains("player") ||
                        pkg.contains("gallery") ||
                        pkg.contains("photos") ||
                        pkg.contains("media") ||
                        pkg.contains("tube")
                    ) {
                        isPlayingVideo = true
                        break
                    }
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }

        // Fallback: if a gallery/MX/local video player plays audio without a MediaSession, catch it!
        if (!isPlayingVideo && !isPlayingMusicOnly) {
            try {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                if (am.isMusicActive) {
                    isPlayingVideo = true
                }
            } catch (_: Exception) {
            }
        }

        if (isPlayingVideo) {
            stoppedTicks = 0
            if (!lastReportedPlaying) {
                lastReportedPlaying = true
                sendState(true)
            }
        } else {
            // Wait ~2 seconds before returning so swiping between Shorts stays smooth!
            if (lastReportedPlaying) {
                stoppedTicks++
                if (stoppedTicks >= 2) {
                    lastReportedPlaying = false
                    stoppedTicks = 0
                    sendState(false)
                }
            }
        }
    }

    private fun sendState(playing: Boolean) {
        val intent = Intent(PetOverlayService.ACTION_VIDEO_STATE).apply {
            setPackage(packageName)
            putExtra(PetOverlayService.EXTRA_VIDEO_PLAYING, playing)
        }
        sendBroadcast(intent)
    }
}
