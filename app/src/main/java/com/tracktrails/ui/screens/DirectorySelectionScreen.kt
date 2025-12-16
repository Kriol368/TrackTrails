package com.tracktrails.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.tracktrails.R
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.ui.components.DirectoryPickerDialog
import com.tracktrails.utils.MusicScanner
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

@Composable
fun DirectorySelectionScreen(
    repository: MusicRepository,
    onBack: () -> Unit,
    onDirectoriesUpdated: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showDirectoryPicker by remember { mutableStateOf(false) }
    var directories by remember { mutableStateOf<List<MusicDirectory>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        directories = repository.getAllMusicDirectories()
    }

    if (showDirectoryPicker) {
        DirectoryPickerDialog(
            onDirectorySelected = { uri ->
                showDirectoryPicker = false
                coroutineScope.launch {
                    isLoading = true
                    scanProgress = "Adding folder..."

                    try {
                        val directoryName = getDirectoryNameFromUri(uri)
                        val directory = MusicDirectory(
                            path = uri.toString(),
                            name = directoryName
                        )
                        repository.insertMusicDirectory(directory)
                        directories = repository.getAllMusicDirectories()

                        scanProgress = "Scanning for music files..."
                        val scanner = MusicScanner(context)
                        val newSongs = scanner.scanDirectoriesForMusic(listOf(directory))

                        scanProgress = "Saving ${newSongs.size} songs..."
                        newSongs.forEach { song ->
                            repository.insertOrUpdateSong(song)
                        }

                        onDirectoriesUpdated()
                    } catch (_: Exception) {
                    } finally {
                        isLoading = false
                        scanProgress = ""
                    }
                }
            },
            onCancel = {
                showDirectoryPicker = false
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                        )
                    )
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp)
                    .padding(bottom = 24.dp)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Music Folders",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${directories.size} folders added",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    IconButton(
                        onClick = { showDirectoryPicker = true },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.add_folder),
                            contentDescription = "Add Folder",
                            modifier = Modifier.size(32.dp),
                            tint = Color.White
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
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
                            showDirectoryPicker = true
                        }
                    } else {
                        DirectoriesList(
                            directories = directories,
                            onDelete = { directory ->
                                coroutineScope.launch {
                                    isLoading = true
                                    scanProgress = "Removing folder..."

                                    try {
                                        val allSongs = repository.getAllSongs()
                                        allSongs.filter { song ->
                                            song.filePath.contains(directory.path) ||
                                                    song.filePath.startsWith(directory.path)
                                        }

                                        repository.deleteMusicDirectory(directory.id)

                                        val remainingDirectories =
                                            repository.getAllMusicDirectories()

                                        scanProgress = "Cleaning songs database..."
                                        repository.clearAllSongs()

                                        if (remainingDirectories.isNotEmpty()) {
                                            scanProgress = "Scanning remaining folders..."
                                            val scanner = MusicScanner(context)
                                            val newSongs =
                                                scanner.scanDirectoriesForMusic(remainingDirectories)

                                            scanProgress = "Saving ${newSongs.size} songs..."
                                            newSongs.forEach { song ->
                                                repository.insertOrUpdateSong(song)
                                            }

                                            scanProgress = "Cleaning up orphaned assignments..."
                                            val updatedSongs = repository.getAllSongs()
                                            val updatedSongPaths =
                                                updatedSongs.map { it.filePath }.toSet()

                                            val allAssignments = repository.getAllAssignments()
                                            allAssignments.forEach { assignment ->
                                                if (assignment.songFilePath !in updatedSongPaths) {
                                                    repository.deleteAssignment(assignment.id)
                                                }
                                            }
                                        } else {
                                            repository.clearAllAssignments()
                                        }

                                        directories = remainingDirectories
                                        onDirectoriesUpdated()

                                    } catch (_: Exception) {
                                    } finally {
                                        isLoading = false
                                        scanProgress = ""
                                    }
                                }
                            })
                    }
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
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        RoundedCornerShape(24.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.folder),
                    contentDescription = "No folders",
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "No music folders",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Add folders containing your music files",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onAddDirectory,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add Music Folder")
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ) {
        items(directories) { directory ->
            DirectoryItem(
                directory = directory,
                onDelete = { onDelete(directory) }
            )
            Spacer(modifier = Modifier.height(12.dp))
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
        shape = RoundedCornerShape(16.dp)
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
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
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
                modifier = Modifier.size(40.dp)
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
        decodedSegment?.substringAfter(":")?.substringAfterLast("/") ?: "Music Folder"
    } catch (_: Exception) {
        "Music Folder"
    }
}