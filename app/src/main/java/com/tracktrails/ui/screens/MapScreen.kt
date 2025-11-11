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

    val locationTracker = remember { LocationTracker(context) }
    var userLocation by remember { mutableStateOf<android.location.Location?>(null) }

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

    LaunchedEffect(Unit) {
        locationTracker.startLocationTracking()
        availableSongs = repository.getAllSongs()
    }

    DisposableEffect(Unit) {
        onDispose {
            locationTracker.stopLocationTracking()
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
                                errorMessage = "No songs available. Add music folders first."
                            } else {
                                showSongPicker = true
                            }
                        } else {
                            errorMessage = "Could not detect street name"
                        }
                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = "Error: ${e.message}"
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
    }

    if (showSongPicker && detectedStreetName != null) {
        SongPickerDialog(
            streetName = detectedStreetName!!,
            songs = availableSongs,
            onDismiss = {
                showSongPicker = false
                selectedLocation = null
            },
            onSongSelected = { song ->
                selectedLocation?.let { (lat, lon) ->
                    coroutineScope.launch {
                        try {
                            val assignment = StreetAssignment(
                                streetName = detectedStreetName!!,
                                latitude = lat,
                                longitude = lon,
                                songId = song.id
                            )

                            repository.insertOrUpdateStreetAssignment(assignment)
                            onAssignmentCreated()

                        } catch (e: Exception) {
                            errorMessage = "Error creating assignment"
                        } finally {
                            showSongPicker = false
                            detectedStreetName = null
                            selectedLocation = null
                        }
                    }
                }
            }
        )
    }
}