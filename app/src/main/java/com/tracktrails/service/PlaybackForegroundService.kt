package com.tracktrails.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.tracktrails.domain.models.Song

class PlaybackForegroundService : Service() {
    private val binder = PlaybackBinder()
    private lateinit var audioPlaybackManager: AudioPlaybackManager
    private lateinit var notificationManager: NotificationManager

    private var currentStreet: String? = null

    companion object {
        const val NOTIFICATION_ID = 1
        const val CHANNEL_ID = "tracktrails_playback_channel"
    }

    inner class PlaybackBinder : Binder() {
        fun getService(): PlaybackForegroundService = this@PlaybackForegroundService
    }

    override fun onCreate() {
        super.onCreate()
        audioPlaybackManager = AudioPlaybackManager(this)
        notificationManager = getSystemService(NotificationManager::class.java)
        createNotificationChannel()

        audioPlaybackManager.onPlaybackComplete = {
            currentStreet = null
            updateNotification("Playback completed", null)
        }

        audioPlaybackManager.onPlaybackError = { error ->
            updateNotification("Error: $error", null)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification("TrackTrails", "Ready to play street music", null)
        startForeground(NOTIFICATION_ID, notification)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    fun playSongOnStreet(song: Song, streetName: String) {
        currentStreet = streetName
        audioPlaybackManager.playSong(song)
        updateNotification("Playing on $streetName", song)
    }

    fun stopPlayback() {
        try {
            audioPlaybackManager.stop()
            currentStreet = null
            updateNotification("Stopped", null)
        } catch (e: Exception) {
            Log.e("PlaybackService", "Error stopping playback", e)
            currentStreet = null
        }
    }

    fun pausePlayback() {
        audioPlaybackManager.pause()
        updateNotification("Paused on $currentStreet", audioPlaybackManager.getCurrentSong())
    }

    fun resumePlayback() {
        audioPlaybackManager.resume()
        updateNotification("Playing on $currentStreet", audioPlaybackManager.getCurrentSong())
    }

    fun isPlaying(): Boolean = audioPlaybackManager.isPlaying()

    fun getCurrentStreet(): String? = currentStreet
    fun getCurrentSong(): Song? = audioPlaybackManager.getCurrentSong()

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Street Music Playback",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows current street music playback"
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun createNotification(title: String, text: String, song: Song?): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)

        return builder.build()
    }

    private fun updateNotification(status: String, song: Song?) {
        val title = song?.let { "${it.title} - ${it.artist}" } ?: "TrackTrails"
        val notification = createNotification(title, status, song)
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        audioPlaybackManager.stop()
    }
}