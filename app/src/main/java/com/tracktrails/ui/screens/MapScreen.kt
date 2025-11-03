package com.tracktrails.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.Song
import com.tracktrails.domain.models.StreetAssignment
import com.tracktrails.ui.components.OSMMapView
import com.tracktrails.utils.GeocodingHelper
import kotlinx.coroutines.launch
import com.tracktrails.ui.components.SongPickerDialog
import com.tracktrails.utils.MusicScanner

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

    LaunchedEffect(Unit) {
        isLoading = true
        val directories = repository.getAllMusicDirectories()
        if (directories.isNotEmpty()) {
            val scanner = MusicScanner(context)
            val scannedSongs = scanner.scanDirectoriesForMusic(directories)
            scannedSongs.forEach { song ->
                repository.insertSong(song)
            }
            availableSongs = scannedSongs
        } else {
            availableSongs = repository.getAllSongs()
            if (availableSongs.isEmpty()) {
                // Show message to add directories first
                errorMessage = "No music directories added. Please add music directories first."
            }
        }
        isLoading = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OSMMapView(
            onMapTap = { lat, lon ->
                selectedLocation = Pair(lat, lon)
                isLoading = true
                errorMessage = null

                coroutineScope.launch {
                    val streetName = GeocodingHelper.getStreetNameFromCoordinates(lat, lon)
                    isLoading = false
                    if (streetName != null) {
                        detectedStreetName = streetName
                        showSongPicker = true
                    } else {
                        errorMessage = "Could not detect street name at this location"
                    }
                }
            }
        )

        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }

        errorMessage?.let { message ->
            Text(
                text = "Error: $message",
                modifier = Modifier.align(Alignment.TopCenter),
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    if (showSongPicker && detectedStreetName != null) {
        SongPickerDialog(
            streetName = detectedStreetName!!,
            songs = availableSongs,
            onDismiss = {
                showSongPicker = false
                detectedStreetName = null
                selectedLocation = null
            },
            onSongSelected = { song ->
                selectedLocation?.let { (lat, lon) ->
                    coroutineScope.launch {
                        val assignment = StreetAssignment(
                            streetName = detectedStreetName!!,
                            latitude = lat,
                            longitude = lon,
                            songId = song.id
                        )
                        repository.insertStreetAssignment(assignment)
                        onAssignmentCreated()
                    }
                }
            }
        )
    }
}