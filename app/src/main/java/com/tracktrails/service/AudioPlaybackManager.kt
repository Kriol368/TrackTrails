package com.tracktrails.service

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.tracktrails.domain.models.Song
import java.io.IOException
import androidx.core.net.toUri

class AudioPlaybackManager(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var currentSong: Song? = null

    var onPlaybackComplete: (() -> Unit)? = null
    var onPlaybackError: ((String) -> Unit)? = null

    fun playSong(song: Song) {
        try {
            // Stop current playback
            stop()

            mediaPlayer = MediaPlayer().apply {
                setDataSource(context, song.filePath.toUri())
                setOnPreparedListener { mp ->
                    mp.start()
                    currentSong = song
                    Log.d("AudioPlayback", "Now playing: ${song.title}")
                }
                setOnCompletionListener {
                    onPlaybackComplete?.invoke()
                    currentSong = null
                }
                setOnErrorListener { mp, what, extra ->
                    onPlaybackError?.invoke("Playback error: $what, $extra")
                    true
                }
                prepareAsync() // Use async to avoid blocking UI
            }
        } catch (e: IOException) {
            onPlaybackError?.invoke("File not found: ${e.message}")
        } catch (e: IllegalArgumentException) {
            onPlaybackError?.invoke("Invalid file: ${e.message}")
        } catch (e: SecurityException) {
            onPlaybackError?.invoke("Permission denied: ${e.message}")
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