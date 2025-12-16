package com.tracktrails.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.Song
import com.tracktrails.domain.models.StreetAssignment
import com.tracktrails.service.LocationTracker
import com.tracktrails.ui.components.OSMMapView
import com.tracktrails.ui.components.SongPickerDialog
import com.tracktrails.utils.GeocodingHelper
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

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
                    val streetName = GeocodingHelper.getStreetNameFromCoordinates(lat, lon)
                    isLoading = false

                    if (streetName != null) {
                        detectedStreetName = streetName
                        showSongPicker = true
                    } else {
                        errorMessage = "Could not detect street name"
                    }
                }
            }
        )

        FloatingActionButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .statusBarsPadding(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier =  Modifier.size(32.dp))
        }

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

    if (showSongPicker && detectedStreetName != null && selectedLocation != null) {
        val currentStreetName = detectedStreetName!!
        val currentLocation = selectedLocation!!

        SongPickerDialog(
            streetName = currentStreetName,
            songs = availableSongs,
            onDismiss = {
                showSongPicker = false
            },
            onSongSelected = { song ->
                coroutineScope.launch {
                    val assignment = StreetAssignment(
                        streetName = currentStreetName,
                        latitude = currentLocation.first,
                        longitude = currentLocation.second,
                        songFilePath = song.filePath
                    )

                    repository.insertOrUpdateStreetAssignment(assignment)
                    onAssignmentCreated()
                }

                showSongPicker = false
            }
        )
    }
}