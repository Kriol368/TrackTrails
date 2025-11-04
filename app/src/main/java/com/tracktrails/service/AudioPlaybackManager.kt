package com.tracktrails.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.net.toUri
import com.tracktrails.domain.models.Song
import java.io.IOException

class AudioPlaybackManager(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var currentSong: Song? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    var onPlaybackComplete: (() -> Unit)? = null
    var onPlaybackError: ((String) -> Unit)? = null

// En AudioPlaybackManager.kt, modifica la función playSong:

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

                    // ✅ MODIFICADO: Manejar tanto URIs como rutas de archivo
                    if (song.filePath.startsWith("content://")) {
                        // Es un URI de ContentResolver
                        val uri = Uri.parse(song.filePath)
                        Log.d("AudioPlayback", "🎵 Reproduciendo desde URI: $uri")
                        setDataSource(context, uri)
                    } else {
                        // Es una ruta de archivo tradicional
                        Log.d("AudioPlayback", "🎵 Reproduciendo desde archivo: ${song.filePath}")
                        setDataSource(context, song.filePath.toUri())
                    }

                    setOnPreparedListener { mp ->
                        mp.start()
                        currentSong = song
                        Log.d("AudioPlayback", "▶️ Now playing: ${song.title}")
                    }
                    setOnCompletionListener {
                        onPlaybackComplete?.invoke()
                        currentSong = null
                        abandonAudioFocus()
                    }
                    setOnErrorListener { mp, what, extra ->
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
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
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

            audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).build()
            audioManager.abandonAudioFocusRequest(focusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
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
        mediaPlayer?.start()
    }

    fun isPlaying(): Boolean {
        return mediaPlayer?.isPlaying ?: false
    }

    fun getCurrentSong(): Song? = currentSong
}