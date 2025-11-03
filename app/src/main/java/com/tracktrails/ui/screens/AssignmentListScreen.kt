package com.tracktrails.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.StreetAssignment
import com.tracktrails.domain.models.Song
import kotlinx.coroutines.launch

@Composable
fun AssignmentListScreen(
    repository: MusicRepository,
    onNavigateToMap: () -> Unit,
    onNavigateToDirectorySelection: () -> Unit, // Add this parameter
    onAssignmentDeleted: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var assignments by remember { mutableStateOf<List<StreetAssignment>>(emptyList()) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Load data when screen appears
    LaunchedEffect(Unit) {
        isLoading = true
        assignments = repository.getAllAssignments()
        songs = repository.getAllSongs()
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Your Street Assignments",
                style = MaterialTheme.typography.headlineSmall
            )

            Row {
                // Add directory management button
                IconButton(onClick = onNavigateToDirectorySelection) {
                    Icon(Icons.Default.Email, contentDescription = "Manage Directories")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = onNavigateToMap) {
                    Icon(Icons.Default.Email, contentDescription = "Add Assignment")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add New")
                }
            }
        }

        // ... rest of your AssignmentListScreen code remains the same
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (assignments.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = "No assignments",
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No street assignments yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Tap 'Add New' to assign songs to streets",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp)
            ) {
                items(assignments) { assignment ->
                    val song = songs.find { it.id == assignment.songId }
                    AssignmentItem(
                        assignment = assignment,
                        song = song,
                        onDelete = {
                            coroutineScope.launch {
                                repository.deleteAssignment(assignment.id)
                                // Refresh the list
                                assignments = repository.getAllAssignments()
                                onAssignmentDeleted()
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun AssignmentItem(
    assignment: StreetAssignment,
    song: Song?,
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
                    text = assignment.streetName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (song != null) {
                    Text(
                        text = "${song.title} • ${song.artist}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "Song not found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    text = "Lat: ${"%.4f".format(assignment.latitude)}, Lon: ${"%.4f".format(assignment.longitude)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete assignment",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}