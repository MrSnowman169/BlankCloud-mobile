package com.mrsnowman.blankcloud.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.mrsnowman.blankcloud.MainActivity
import com.mrsnowman.blankcloud.data.Store

/** Keeps the music playing in the background and with the screen off; draws the media notification. */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Player.init(this)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, Player.exo).setSessionActivity(open).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        // swiped away from the recent apps: the music stops with the app
        Player.exo.pause()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        // the app's own controller keeps the service bound, so the process is closed as a whole
        android.os.Handler(mainLooper).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 400)
    }

    override fun onDestroy() {
        session?.release()
        session = null
        super.onDestroy()
    }
}
