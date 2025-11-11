package com.tracktrails.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.MusicDirectory
import kotlinx.coroutines.launch
import androidx.core.net.toUri
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import com.tracktrails.utils.MusicScanner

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
    var currentOperation by remember { mutableStateOf<OperationType>(OperationType.NONE) }

    val directoryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            result.data?.let { intent ->
                val uriString = intent.getStringExtra("directory_uri")
                if (uriString != null) {
                    coroutineScope.launch {
                        isLoading = true
                        currentOperation = OperationType.ADDING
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
                        } catch (e: Exception) {
                            // Handle error
                        } finally {
                            isLoading = false
                            currentOperation = OperationType.NONE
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
                        Text(
                            text = when (currentOperation) {
                                OperationType.ADDING -> "Adding Folder..."
                                OperationType.DELETING -> "Removing Folder..."
                                else -> "Music Folders"
                            }
                        )
                    } else {
                        Text("Music Folders")
                    }
                },
                navigationIcon = {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (isLoading) {
                        Text(
                            text = scanProgress,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(end = 16.dp)
                        )
                    } else {
                        IconButton(
                            onClick = {
                                val intent = Intent(context, DirectoryPickerActivity::class.java)
                                directoryPickerLauncher.launch(intent)
                            }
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
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "Please wait...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                if (directories.isEmpty() && !isLoading) {
                    EmptyDirectoriesView {
                        val intent = Intent(context, DirectoryPickerActivity::class.java)
                        directoryPickerLauncher.launch(intent)
                    }
                } else if (!isLoading) {
                    DirectoriesList(
                        directories = directories,
                        onDelete = { directory ->
                            coroutineScope.launch {
                                isLoading = true
                                currentOperation = OperationType.DELETING
                                scanProgress = "Removing folder and songs..."

                                try {
                                    val allSongs = repository.getAllSongs()
                                    val songsToRemove = allSongs.filter { song ->
                                        song.filePath.contains(getDirectoryIdentifier(directory.path))
                                    }

                                    scanProgress = "Removing ${songsToRemove.size} songs..."
                                    songsToRemove.forEach { song ->
                                        repository.getAllAssignments()
                                            .filter { it.songId == song.id }
                                            .forEach { assignment ->
                                                repository.deleteAssignment(assignment.id)
                                            }
                                    }

                                    scanProgress = "Removing folder..."
                                    repository.deleteMusicDirectory(directory.id)
                                    directories = repository.getAllMusicDirectories()
                                    onDirectoriesUpdated()
                                } catch (e: Exception) {
                                    // Handle error
                                } finally {
                                    isLoading = false
                                    currentOperation = OperationType.NONE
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
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "Add folders with your music",
                style = MaterialTheme.typography.bodyMedium,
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
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = getFriendlyPath(directory.path),
                    style = MaterialTheme.typography.bodyMedium,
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
                val path = fullPath.removePrefix("content://com.android.externalstorage.documents/tree/")
                val decodedPath = URLDecoder.decode(path, StandardCharsets.UTF_8.name())
                val folderName = decodedPath.substringAfterLast("/").substringAfter(":")
                if (folderName.isEmpty()) "Internal Storage" else folderName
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
    } catch (e: Exception) {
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

private fun getDirectoryIdentifier(directoryPath: String): String {
    return try {
        when {
            directoryPath.startsWith("content://com.android.externalstorage.documents/tree/") -> {
                val path = directoryPath.removePrefix("content://com.android.externalstorage.documents/tree/")
                URLDecoder.decode(path, StandardCharsets.UTF_8.name())
            }
            else -> directoryPath
        }
    } catch (e: Exception) {
        directoryPath
    }
}

private enum class OperationType {
    NONE, ADDING, DELETING
}