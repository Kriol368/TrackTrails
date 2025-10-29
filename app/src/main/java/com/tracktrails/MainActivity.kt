package com.tracktrails

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.service.PlaybackForegroundService
import com.tracktrails.service.PlaybackManager
import com.tracktrails.service.PlaybackState
import com.tracktrails.ui.components.PlaybackController
import com.tracktrails.ui.screens.AssignmentListScreen
import com.tracktrails.ui.screens.MapScreen
import com.tracktrails.ui.screens.PermissionScreen
import com.tracktrails.ui.theme.TrackTrailsTheme
import com.tracktrails.utils.rememberPermissionState


class MainActivity : ComponentActivity() {
    private lateinit var repository: MusicRepository
    private lateinit var playbackManager: PlaybackManager
    private var isServiceBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            val binder = service as PlaybackForegroundService.PlaybackBinder
            playbackManager.setPlaybackService(binder.getService())
            isServiceBound = true
        }

        override fun onServiceDisconnected(arg0: ComponentName) {
            isServiceBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            Log.d("TrackTrails", "Starting app...")
            repository = MusicRepository(this)
            playbackManager = PlaybackManager(this, repository)

            // IMPORTANT: Add lifecycle observer AFTER initialization
            lifecycle.addObserver(playbackManager)

            setContent {
                TrackTrailsTheme {
                    AppContent(
                        repository = repository,
                        playbackManager = playbackManager
                    )
                }
            }

        } catch (e: Exception) {
            Log.e("TrackTrails", "App crashed on startup", e)
            setContent {
                TrackTrailsTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("App crashed: ${e.message}")
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val intent = Intent(this, PlaybackForegroundService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onStop() {
        super.onStop()
        if (isServiceBound) {
            unbindService(serviceConnection)
            isServiceBound = false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        lifecycle.removeObserver(playbackManager)
    }
}

@Composable
fun AppContent(
    repository: MusicRepository,
    playbackManager: PlaybackManager
) {
    val context = LocalContext.current
    val permissionState = rememberPermissionState()

    // Use derivedStateOf to prevent recomposition issues
    val showMainApp by remember {
        derivedStateOf { permissionState.hasLocationPermission }
    }

    // Add a LaunchedEffect to handle permission changes
    LaunchedEffect(permissionState.hasLocationPermission) {
        if (permissionState.hasLocationPermission) {
            Log.d("AppContent", "Location permission granted, showing main app")
        }
    }

    // Show permissions screen first
    if (!showMainApp) {
        PermissionScreen(
            permissionState = permissionState,
            onPermissionsGranted = {
                // This will trigger recomposition through derivedStateOf
                Log.d("AppContent", "Permissions granted callback")
            }
        )
    } else {
        // Main app content
        MainAppContent(repository, playbackManager)
    }
}

@Composable
fun MainAppContent(
    repository: MusicRepository,
    playbackManager: PlaybackManager
) {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.AssignmentList) }
    val playbackState by playbackManager.playbackState.collectAsState()
    val currentStreet by playbackManager.currentStreet.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        // Main content
        Box(modifier = Modifier.weight(1f)) {
            when (currentScreen) {
                Screen.AssignmentList -> {
                    AssignmentListScreen(
                        repository = repository,
                        onNavigateToMap = {
                            currentScreen = Screen.Map
                        },
                        onAssignmentDeleted = {
                            // Refresh if needed
                        }
                    )
                }
                Screen.Map -> {
                    MapScreen(
                        repository = repository,
                        onAssignmentCreated = {
                            currentScreen = Screen.AssignmentList
                        }
                    )
                }
            }
        }

        // Playback controller at bottom
        PlaybackController(
            isPlaying = playbackState is PlaybackState.Playing,
            currentSong = when (playbackState) {
                is PlaybackState.Playing -> (playbackState as PlaybackState.Playing).song
                is PlaybackState.Paused -> (playbackState as PlaybackState.Paused).song
                else -> null
            },
            currentStreet = currentStreet,
            onPlayPause = {
                try {
                    when (playbackState) {
                        is PlaybackState.Playing -> playbackManager.pausePlayback()
                        is PlaybackState.Paused -> playbackManager.resumePlayback()
                        is PlaybackState.Stopped -> playbackManager.startPlayback()
                    }
                } catch (e: Exception) {
                    Log.e("TrackTrails", "Playback error", e)
                }
            },
            onStop = {
                try {
                    playbackManager.stopPlayback()
                } catch (e: Exception) {
                    Log.e("TrackTrails", "Stop error", e)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

sealed class Screen {
    object AssignmentList : Screen()
    object Map : Screen()
}