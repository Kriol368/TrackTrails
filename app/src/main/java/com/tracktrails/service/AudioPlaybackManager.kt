package com.tracktrails.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import com.tracktrails.domain.models.Song
import java.io.IOException
import androidx.core.net.toUri

class AudioPlaybackManager(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var currentSong: Song? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    var onPlaybackComplete: (() -> Unit)? = null
    var onPlaybackError: ((String) -> Unit)? = null

    fun playSong(song: Song) {
        try {
            if (requestAudioFocus()) {
                stop()

                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )

                    val uri = if (song.filePath.startsWith("content://")) {
                        song.filePath.toUri()
                    } else {
                        song.filePath.toUri()
                    }

                    Log.d("AudioPlayback", "Reproduciendo: ${song.title} desde: $uri")
                    setDataSource(context, uri)

                    setOnPreparedListener { mp ->
                        mp.start()
                        currentSong = song
                        Log.d("AudioPlayback", "▶ Now playing: ${song.title}")
                    }

                    isLooping = true

                    setOnCompletionListener {
                        Log.d("AudioPlayback", "🔄 Song completed, looping...")
                    }

                    setOnErrorListener { _, what, extra ->
                        val errorMsg = "Playback error: $what, $extra"
                        Log.e("AudioPlayback", errorMsg)
                        onPlaybackError?.invoke(errorMsg)
                        abandonAudioFocus()
                        true
                    }
                    prepareAsync()
                }
            } else {
                onPlaybackError?.invoke("Audio focus denied")
            }
        } catch (e: IOException) {
            onPlaybackError?.invoke("File not found: ${e.message}")
            abandonAudioFocus()
        } catch (e: Exception) {
            onPlaybackError?.invoke("Playback failed: ${e.message}")
            abandonAudioFocus()
        }
    }

    private fun requestAudioFocus(): Boolean {
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener { }
            .build()

        return audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).build()
        audioManager.abandonAudioFocusRequest(focusRequest)
    }

    fun stop() {
        mediaPlayer?.let { mp ->
            if (mp.isPlaying) {
                mp.stop()
            }
            mp.release()
        }
        mediaPlayer = null
        currentSong = null
        abandonAudioFocus()
    }

    fun pause() {
        mediaPlayer?.pause()
    }

    fun resume() {
        if (mediaPlayer != null && !isPlaying()) {
            mediaPlayer?.start()
        }
    }

    fun isPlaying(): Boolean {
        return mediaPlayer?.isPlaying ?: false
    }

    fun getCurrentSong(): Song? = currentSong

    fun getCurrentPosition(): Int {
        return mediaPlayer?.currentPosition ?: 0
    }

    fun getDuration(): Int {
        return mediaPlayer?.duration ?: 0
    }

    fun seekTo(position: Int) {
        mediaPlayer?.seekTo(position)
    }

    fun setLooping(looping: Boolean) {
        mediaPlayer?.isLooping = looping
    }

    fun isLooping(): Boolean {
        return mediaPlayer?.isLooping ?: false
    }
}