package com.tracktrails.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.utils.MusicScanner
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectorySelectionScreen(
    repository: MusicRepository,
    onBack: () -> Unit,
    onDirectoriesUpdated: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var directories by remember { mutableStateOf<List<MusicDirectory>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableStateOf("") }

    val directoryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            result.data?.let { intent ->
                val uriString = intent.getStringExtra("directory_uri")
                if (uriString != null) {
                    coroutineScope.launch {
                        isLoading = true
                        scanProgress = "Adding folder..."

                        try {
                            val directoryName = getDirectoryNameFromUri(uriString.toUri())
                            val directory = MusicDirectory(
                                path = uriString,
                                name = directoryName
                            )
                            repository.insertMusicDirectory(directory)
                            directories = repository.getAllMusicDirectories()

                            scanProgress = "Scanning for music files..."
                            val scanner = MusicScanner(context)
                            val newSongs = scanner.scanDirectoriesForMusic(listOf(directory))

                            scanProgress = "Saving ${newSongs.size} songs..."
                            newSongs.forEach { song ->
                                repository.insertSong(song)
                            }

                            onDirectoriesUpdated()
                        } catch (_: Exception) {
                        } finally {
                            isLoading = false
                            scanProgress = ""
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        directories = repository.getAllMusicDirectories()
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    if (isLoading) {
                        Text("Processing...", style = MaterialTheme.typography.titleLarge)
                    } else {
                        Text("Music Folders", style = MaterialTheme.typography.titleLarge)
                    }
                },
                navigationIcon = {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        IconButton(
                            onClick = onBack,
                            enabled = true
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (isLoading) {
                        Text(
                            text = scanProgress,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(end = 16.dp)
                        )
                    } else {
                        IconButton(
                            onClick = {
                                val intent = Intent(context, DirectoryPickerActivity::class.java)
                                directoryPickerLauncher.launch(intent)
                            },
                            enabled = true
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Folder")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = scanProgress,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Please wait...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isLoading) 0.3f else 1f)
            ) {
                if (directories.isEmpty()) {
                    EmptyDirectoriesView {
                        val intent = Intent(context, DirectoryPickerActivity::class.java)
                        directoryPickerLauncher.launch(intent)
                    }
                } else {
                    DirectoriesList(
                        directories = directories,
                        onDelete = { directory ->
                            coroutineScope.launch {
                                isLoading = true
                                scanProgress = "Removing folder..."

                                try {
                                    repository.deleteMusicDirectory(directory.id)

                                    val remainingDirectories = repository.getAllMusicDirectories()

                                    scanProgress = "Cleaning songs database..."
                                    repository.clearAllSongs()

                                    val allAssignments = repository.getAllAssignments()
                                    allAssignments.forEach { assignment ->
                                        repository.deleteAssignment(assignment.id)
                                    }

                                    if (remainingDirectories.isNotEmpty()) {
                                        scanProgress = "Scanning remaining folders..."
                                        val scanner = MusicScanner(context)
                                        val newSongs =
                                            scanner.scanDirectoriesForMusic(remainingDirectories)

                                        scanProgress = "Saving ${newSongs.size} songs..."
                                        newSongs.forEach { song ->
                                            repository.insertSong(song)
                                        }
                                    }

                                    directories = remainingDirectories
                                    onDirectoriesUpdated()

                                } catch (_: Exception) {
                                } finally {
                                    isLoading = false
                                    scanProgress = ""
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDirectoriesView(onAddDirectory: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Add,
                contentDescription = "No folders",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No music folders",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Add folders with your music",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onAddDirectory) {
                Icon(Icons.Default.Add, contentDescription = "Select")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select Folder")
            }
        }
    }
}

@Composable
private fun DirectoriesList(
    directories: List<MusicDirectory>,
    onDelete: (MusicDirectory) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        items(directories) { directory ->
            DirectoryItem(
                directory = directory,
                onDelete = { onDelete(directory) }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun DirectoryItem(
    directory: MusicDirectory,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = directory.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = getFriendlyPath(directory.path),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = true
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete folder",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun getFriendlyPath(fullPath: String): String {
    return try {
        when {
            fullPath.startsWith("content://com.android.externalstorage.documents/tree/") -> {
                val path =
                    fullPath.removePrefix("content://com.android.externalstorage.documents/tree/")
                val decodedPath = URLDecoder.decode(path, StandardCharsets.UTF_8.name())
                val folderName = decodedPath.substringAfterLast("/").substringAfter(":")
                folderName.ifEmpty { "Internal Storage" }
            }

            fullPath.startsWith("content://") -> {
                val uri = fullPath.toUri()
                val lastSegment = uri.lastPathSegment
                if (lastSegment != null && (lastSegment.contains("%") || lastSegment.contains(":"))) {
                    URLDecoder.decode(lastSegment, StandardCharsets.UTF_8.name())
                        .substringAfter(":")
                        .substringAfterLast("/")
                } else {
                    lastSegment ?: "Storage"
                }
            }

            fullPath.startsWith("/storage/") -> {
                val decodedPath = URLDecoder.decode(fullPath, StandardCharsets.UTF_8.name())
                decodedPath.substringAfterLast("/")
            }

            else -> {
                val decodedPath = URLDecoder.decode(fullPath, StandardCharsets.UTF_8.name())
                decodedPath.substringAfterLast("/")
            }
        }
    } catch (_: Exception) {
        "Music Folder"
    }
}

private fun getDirectoryNameFromUri(uri: Uri): String {
    return try {
        val lastSegment = uri.lastPathSegment
        val decodedSegment = if (lastSegment?.contains("%") == true) {
            URLDecoder.decode(lastSegment, StandardCharsets.UTF_8.name())
        } else {
            lastSegment
        }

        when {
            decodedSegment?.contains("Music", ignoreCase = true) == true -> "Music"
            decodedSegment?.contains("Download", ignoreCase = true) == true -> "Downloads"
            decodedSegment?.contains("DCIM", ignoreCase = true) == true -> "Photos"
            decodedSegment?.contains("Documents", ignoreCase = true) == true -> "Documents"
            decodedSegment?.contains("audio", ignoreCase = true) == true -> "Audio"
            decodedSegment?.contains("Celeste", ignoreCase = true) == true -> "Celeste OST"
            decodedSegment?.contains("VideoGames", ignoreCase = true) == true -> "Video Games"
            decodedSegment?.contains("FLAC", ignoreCase = true) == true -> "FLAC Music"
            else -> {
                decodedSegment?.substringAfter(":")?.substringAfterLast("/") ?: "Music Folder"
            }
        }
    } catch (_: Exception) {
        "Music Folder"
    }
}