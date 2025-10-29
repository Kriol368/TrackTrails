package com.tracktrails.service

import android.content.Context
import android.content.Intent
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
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Stopped)
    val playbackState: StateFlow<PlaybackState> = _playbackState

    private val _currentStreet = MutableStateFlow<String?>(null)
    val currentStreet: StateFlow<String?> = _currentStreet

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

        setupLocationListener()
        startLocationListening()

        _playbackState.value = PlaybackState.Playing(song = null)
    }

    fun stopPlayback() {
        playbackService?.stopPlayback()
        locationTracker.stopLocationTracking()

        // Stop foreground service
        val intent = Intent(context, PlaybackForegroundService::class.java)
        context.stopService(intent)

        _playbackState.value = PlaybackState.Stopped
        _currentStreet.value = null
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
            song = playbackService?.getCurrentSong()
        )
    }

    fun setPlaybackService(service: PlaybackForegroundService) {
        this.playbackService = service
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
        val streetName = GeocodingHelper.getStreetNameFromCoordinates(lat, lon)
        streetName?.let { street ->
            _currentStreet.value = street

            val assignments = repository.getAllAssignments()
            val assignment = assignments.find { it.streetName == street }

            assignment?.let { assignedStreet ->
                val song = repository.getAllSongs().find { it.id == assignedStreet.songId }
                song?.let {
                    playbackService?.playSongOnStreet(it, street)
                    _playbackState.value = PlaybackState.Playing(song = it)
                } ?: run {
                    playbackService?.stopPlayback()
                    _playbackState.value = PlaybackState.Playing(song = null)
                }
            } ?: run {
                playbackService?.stopPlayback()
                _playbackState.value = PlaybackState.Playing(song = null)
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        super.onDestroy(owner)
        stopPlayback()
    }
}

sealed class PlaybackState {
    object Stopped : PlaybackState()
    data class Playing(val song: Song?) : PlaybackState()
    data class Paused(val song: Song?, val street: String?) : PlaybackState()
}