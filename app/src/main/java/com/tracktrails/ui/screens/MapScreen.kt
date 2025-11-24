package com.tracktrails.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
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
import kotlinx.coroutines.launch
import com.tracktrails.ui.components.SongPickerDialog
import org.osmdroid.util.GeoPoint
import com.tracktrails.service.LocationTracker
import androidx.compose.runtime.DisposableEffect

@Composable
fun MapScreen(
    repository: MusicRepository,
    onBack: () -> Unit,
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

        FloatingActionButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
        }

        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }

        errorMessage?.let { message ->
            Text(
                text = message,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 72.dp, start = 16.dp, end = 16.dp),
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

                        } catch (_: Exception) {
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