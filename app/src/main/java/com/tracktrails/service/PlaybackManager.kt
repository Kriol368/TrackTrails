package com.tracktrails.service

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.Song
import com.tracktrails.utils.GeocodingHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PlaybackManager(
    private val context: Context,
    private val repository: MusicRepository
) : DefaultLifecycleObserver {

    private var playbackService: PlaybackForegroundService? = null
    private val locationTracker = LocationTracker(context)
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Stopped)
    val playbackState: StateFlow<PlaybackState> = _playbackState

    private val _currentStreet = MutableStateFlow<String?>(null)
    val currentStreet: StateFlow<String?> = _currentStreet

    private var lastPlayedStreet: String? = null
    private var lastPlayedSongPath: String? = null

    init {
        setupLocationListener()
    }

    private fun setupLocationListener() {
        locationTracker.setOnLocationUpdate { lat, lon ->
            onNewLocation(lat, lon)
        }
    }

    fun startPlayback() {
        val intent = Intent(context, PlaybackForegroundService::class.java)
        context.startService(intent)

        startLocationListening()

        _playbackState.value = PlaybackState.Playing(song = null, street = null)
    }

    fun stopPlayback() {
        try {
            playbackService?.stopPlayback()

            locationTracker.stopLocationTracking()

            _playbackState.value = PlaybackState.Stopped
            _currentStreet.value = null
            lastPlayedStreet = null
            lastPlayedSongPath = null

            val intent = Intent(context, PlaybackForegroundService::class.java)
            context.stopService(intent)

        } catch (e: Exception) {
            Log.e("PlaybackManager", "Error stopping playback", e)
            _playbackState.value = PlaybackState.Stopped
            _currentStreet.value = null
        }
    }

    fun pausePlayback() {
        playbackService?.pausePlayback()
        _playbackState.value = PlaybackState.Paused(
            song = playbackService?.getCurrentSong(),
            street = _currentStreet.value
        )
    }

    fun resumePlayback() {
        playbackService?.resumePlayback()
        _playbackState.value = PlaybackState.Playing(
            song = playbackService?.getCurrentSong(),
            street = _currentStreet.value
        )
    }

    fun setPlaybackService(service: PlaybackForegroundService) {
        this.playbackService = service
        if (service.isPlaying()) {
            _playbackState.value = PlaybackState.Playing(
                song = service.getCurrentSong(),
                street = _currentStreet.value
            )
        }
    }

    private fun startLocationListening() {
        locationTracker.startLocationTracking()
    }

    fun onNewLocation(lat: Double, lon: Double) {
        coroutineScope.launch {
            checkStreetAssignment(lat, lon)
        }
    }

    private suspend fun checkStreetAssignment(lat: Double, lon: Double) {
        try {
            val streetName = GeocodingHelper.getStreetNameFromCoordinates(lat, lon)
            streetName?.let { street ->
                _currentStreet.value = street

                val assignments = repository.getAllAssignments()
                val assignment = assignments.find { it.streetName == street }

                if (assignment != null) {
                    val song = repository.getSongByFilePath(assignment.songFilePath)
                    song?.let {
                        if (street != lastPlayedStreet || it.filePath != lastPlayedSongPath) {
                            playbackService?.playSongOnStreet(it, street)
                            _playbackState.value = PlaybackState.Playing(song = it, street = street)
                            lastPlayedStreet = street
                            lastPlayedSongPath = it.filePath
                        } else {
                            if (_playbackState.value is PlaybackState.Playing) {
                                val currentState = _playbackState.value as PlaybackState.Playing
                                if (currentState.song?.filePath != it.filePath || currentState.street != street) {
                                    _playbackState.value =
                                        PlaybackState.Playing(song = it, street = street)
                                }
                            }
                        }
                    }
                } else {
                    if (lastPlayedStreet != null) {
                        playbackService?.stopPlayback()
                        _playbackState.value = PlaybackState.Playing(song = null, street = street)
                        lastPlayedStreet = null
                        lastPlayedSongPath = null
                    } else {
                        _playbackState.value = PlaybackState.Playing(song = null, street = street)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        super.onDestroy(owner)
        stopPlayback()
    }
}

sealed class PlaybackState {
    object Stopped : PlaybackState()
    data class Playing(val song: Song?, val street: String?) : PlaybackState()
    data class Paused(val song: Song?, val street: String?) : PlaybackState()
}