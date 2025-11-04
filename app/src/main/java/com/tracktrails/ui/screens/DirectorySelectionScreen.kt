package com.tracktrails.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

    // ✅ CORREGIDO: Recibir solo el URI
    val directoryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            result.data?.let { intent ->
                val uriString = intent.getStringExtra("directory_uri")
                if (uriString != null) {
                    val uri = Uri.parse(uriString)
                    coroutineScope.launch {
                        val directoryName = getDirectoryNameFromUri(uri)
                        val directory = MusicDirectory(
                            path = uriString, // ✅ Guardar el URI como string
                            name = directoryName
                        )
                        repository.insertMusicDirectory(directory)
                        directories = repository.getAllMusicDirectories()
                        onDirectoriesUpdated()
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
                title = { Text("Carpetas de Música") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Atrás")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val intent = Intent(context, DirectoryPickerActivity::class.java)
                        directoryPickerLauncher.launch(intent)
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Agregar Carpeta")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                            repository.deleteMusicDirectory(directory.id)
                            directories = repository.getAllMusicDirectories()
                            onDirectoriesUpdated()
                        }
                    }
                )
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
                contentDescription = "Sin carpetas",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No hay carpetas de música",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "Agrega carpetas con tu música",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onAddDirectory) {
                Icon(Icons.Default.Add, contentDescription = "Seleccionar")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Seleccionar Carpeta")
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
                    text = directory.path,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Eliminar carpeta",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

// ✅ NUEVA función para obtener nombre del URI
private fun getDirectoryNameFromUri(uri: Uri): String {
    return try {
        // Extraer el nombre del último segmento del URI
        val lastSegment = uri.lastPathSegment
        when {
            lastSegment?.contains("Music", ignoreCase = true) == true -> "Música"
            lastSegment?.contains("Download", ignoreCase = true) == true -> "Descargas"
            lastSegment?.contains("DCIM", ignoreCase = true) == true -> "Fotos"
            lastSegment?.contains("Documents", ignoreCase = true) == true -> "Documentos"
            lastSegment?.contains("audio", ignoreCase = true) == true -> "Audios"
            lastSegment?.contains("Celeste", ignoreCase = true) == true -> "Celeste OST"
            lastSegment?.contains("VideoGames", ignoreCase = true) == true -> "Videojuegos"
            lastSegment?.contains("FLAC", ignoreCase = true) == true -> "Música FLAC"
            else -> lastSegment ?: "Carpeta de Música"
        }
    } catch (e: Exception) {
        "Carpeta de Música"
    }
}