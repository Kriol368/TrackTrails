package com.tracktrails

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.service.PlaybackForegroundService
import com.tracktrails.service.PlaybackManager
import com.tracktrails.service.PlaybackState
import com.tracktrails.ui.components.PlaybackController
import com.tracktrails.ui.screens.AssignmentListScreen
import com.tracktrails.ui.screens.DirectorySelectionScreen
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
            Log.d("MainActivity", "Service connected successfully")
        }

        override fun onServiceDisconnected(arg0: ComponentName) {
            isServiceBound = false
            Log.d("MainActivity", "Service disconnected")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            Log.d("TrackTrails", "Starting app...")
            repository = MusicRepository(this)
            playbackManager = PlaybackManager(this, repository)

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
        try {
            val intent = Intent(this, PlaybackForegroundService::class.java)
            bindService(intent, serviceConnection, BIND_AUTO_CREATE)
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to bind service", e)
        }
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
        try {
            lifecycle.removeObserver(playbackManager)
        } catch (e: Exception) {
            Log.e("MainActivity", "Error removing observer", e)
        }
    }
}

@Composable
fun AppContent(
    repository: MusicRepository,
    playbackManager: PlaybackManager
) {
    val context = LocalContext.current
    val permissionState = rememberPermissionState()
    var showMainApp by remember { mutableStateOf(false) }

    LaunchedEffect(permissionState.hasLocationPermission) {
        if (permissionState.hasLocationPermission) {
            showMainApp = true
            Log.d("AppContent", "Permissions granted, showing main app")
        } else {
            showMainApp = false
        }
    }

    LaunchedEffect(Unit) {
        showMainApp = permissionState.hasLocationPermission
    }

    if (showMainApp) {
        MainAppContent(repository, playbackManager)
    } else {
        PermissionScreen(
            permissionState = permissionState,
            onPermissionsGranted = {
                showMainApp = true
            }
        )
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(modifier = Modifier.weight(1f)) {
            when (currentScreen) {
                Screen.AssignmentList -> {
                    AssignmentListScreen(
                        repository = repository,
                        onNavigateToMap = {
                            currentScreen = Screen.Map
                        },
                        onNavigateToDirectorySelection = {
                            currentScreen = Screen.DirectorySelection
                        },
                        onAssignmentDeleted = {
                        }
                    )
                }
                Screen.Map -> {
                    MapScreen(
                        repository = repository,
                        onBack = {
                            currentScreen = Screen.AssignmentList
                        },
                        onAssignmentCreated = {
                            currentScreen = Screen.AssignmentList
                        }
                    )
                }
                Screen.DirectorySelection -> {
                    DirectorySelectionScreen(
                        repository = repository,
                        onBack = {
                            currentScreen = Screen.AssignmentList
                        },
                        onDirectoriesUpdated = {
                        }
                    )
                }
            }
        }

        PlaybackController(
            isPlaying = playbackState is PlaybackState.Playing,
            currentSong = when (playbackState) {
                is PlaybackState.Playing -> (playbackState as PlaybackState.Playing).song
                is PlaybackState.Paused -> (playbackState as PlaybackState.Paused).song
                else -> null
            },
            currentStreet = when (playbackState) {
                is PlaybackState.Playing -> (playbackState as PlaybackState.Playing).street
                is PlaybackState.Paused -> (playbackState as PlaybackState.Paused).street
                else -> null
            },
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
    object DirectorySelection : Screen()
}