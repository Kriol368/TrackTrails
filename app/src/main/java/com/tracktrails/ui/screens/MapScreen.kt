package com.tracktrails.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.domain.models.Song
import com.tracktrails.domain.models.StreetAssignment
import com.tracktrails.ui.components.OSMMapView
import com.tracktrails.utils.GeocodingHelper
import com.tracktrails.utils.MusicScanner
import kotlinx.coroutines.launch
import com.tracktrails.ui.components.SongPickerDialog
import org.osmdroid.util.GeoPoint
import com.tracktrails.service.LocationTracker
import androidx.compose.runtime.DisposableEffect

@Composable
fun MapScreen(
    repository: MusicRepository,
    onAssignmentCreated: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showSongPicker by remember { mutableStateOf(false) }
    var selectedLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var detectedStreetName by remember { mutableStateOf<String?>(null) }
    var availableSongs by remember { mutableStateOf<List<Song>>(emptyList()) }

    var currentDirectories by remember { mutableStateOf<List<MusicDirectory>>(emptyList()) }

    var userLocation by remember { mutableStateOf<android.location.Location?>(null) }

    val locationTracker = remember { LocationTracker(context) }

    LaunchedEffect(Unit) {
        locationTracker.currentLocation.collect { location ->
            userLocation = location
        }
    }

    val userGeoPoint = remember(userLocation) {
        userLocation?.let { location ->
            GeoPoint(location.latitude, location.longitude)
        }
    }

    fun clearAndSaveSongs(repository: MusicRepository, newSongs: List<Song>) {
        val existingSongs = repository.getAllSongs()
        val existingSongsMap = existingSongs.associateBy { it.filePath }

        var newSongsCount = 0
        var skippedSongsCount = 0

        newSongs.forEach { newSong ->
            if (existingSongsMap.containsKey(newSong.filePath)) {
                skippedSongsCount++
            } else {
                val newId = repository.insertSong(newSong)
                if (newId != -1L) {
                    newSongsCount++
                }
            }
        }
    }

    val loadSongs: (Boolean) -> Unit = { forceRescan ->
        coroutineScope.launch {
            try {
                isLoading = true
                errorMessage = null

                val directories = repository.getAllMusicDirectories()
                val directoriesChanged = directories != currentDirectories
                currentDirectories = directories

                if (directories.isEmpty()) {
                    errorMessage = "No music folders added. Go to 'Music Folders' to add some."
                    availableSongs = emptyList()
                } else {
                    val existingSongsCount = repository.getAllSongs().size
                    val shouldScan = forceRescan || directoriesChanged || existingSongsCount == 0

                    if (shouldScan) {
                        val scanner = MusicScanner(context)
                        val scannedSongs = scanner.scanDirectoriesForMusic(directories)

                        if (scannedSongs.isEmpty()) {
                            errorMessage = "No songs found in the selected folders."
                            availableSongs = emptyList()
                        } else {
                            clearAndSaveSongs(repository, scannedSongs)
                            availableSongs = repository.getAllSongs()
                        }
                    } else {
                        availableSongs = repository.getAllSongs()
                    }
                }
            } catch (e: Exception) {
                errorMessage = "Error loading music: ${e.message}"
                availableSongs = emptyList()
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        locationTracker.startLocationTracking()
        loadSongs(false)
    }

    DisposableEffect(Unit) {
        onDispose {
            locationTracker.stopLocationTracking()
        }
    }

    LaunchedEffect(repository.getAllMusicDirectories()) {
        val newDirectories = repository.getAllMusicDirectories()
        if (newDirectories != currentDirectories) {
            loadSongs(true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OSMMapView(
            initialLocation = userGeoPoint,
            onMapTap = { lat, lon ->
                selectedLocation = Pair(lat, lon)
                isLoading = true
                errorMessage = null

                coroutineScope.launch {
                    try {
                        val streetName = GeocodingHelper.getStreetNameFromCoordinates(lat, lon)
                        isLoading = false

                        if (streetName != null) {
                            detectedStreetName = streetName

                            if (availableSongs.isEmpty()) {
                                errorMessage = "No songs available. Reloading..."
                                loadSongs(true)
                            } else {
                                showSongPicker = true
                            }
                        } else {
                            errorMessage = "Could not detect street name at this location"
                        }
                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = "Geocoding error: ${e.message}"
                    }
                }
            }
        )

        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }

        errorMessage?.let { message ->
            Text(
                text = message,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (userLocation == null && !isLoading) {
            Text(
                text = "Getting your location...",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (showSongPicker && detectedStreetName != null && availableSongs.isNotEmpty()) {
        SongPickerDialog(
            streetName = detectedStreetName!!,
            songs = availableSongs,
            onDismiss = {
                showSongPicker = false
                selectedLocation = null
            },
            onSongSelected = { song ->
                selectedLocation?.let { (lat, lon) ->
                    val streetNameForAssignment = detectedStreetName

                    coroutineScope.launch {
                        try {
                            if (song.id == 0L) {
                                errorMessage = "Error: Song does not have a valid ID. Reload songs."
                                return@launch
                            }

                            if (streetNameForAssignment == null) {
                                errorMessage = "Error: Could not detect street name."
                                return@launch
                            }

                            val assignment = StreetAssignment(
                                streetName = streetNameForAssignment,
                                latitude = lat,
                                longitude = lon,
                                songId = song.id
                            )

                            val assignmentId = repository.insertOrUpdateStreetAssignment(assignment)

                            if (assignmentId != -1L) {
                                val savedAssignment = repository.getAssignmentByStreetName(streetNameForAssignment)
                                if (savedAssignment != null && savedAssignment.songId == song.id) {
                                    onAssignmentCreated()
                                } else {
                                    errorMessage = "Error: Assignment was not saved correctly."
                                }
                            } else {
                                errorMessage = "Error: Could not save assignment to database."
                            }

                        } catch (e: Exception) {
                            errorMessage = "Error creating assignment: ${e.message}"
                        } finally {
                            showSongPicker = false
                            detectedStreetName = null
                            selectedLocation = null
                        }
                    }
                } ?: run {
                    errorMessage = "Error: Selected location is not valid."
                    showSongPicker = false
                    detectedStreetName = null
                }
            }
        )
    }
}