package com.tracktrails.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tracktrails.ui.theme.TrackTrailsTheme

class DirectoryPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TrackTrailsTheme {
                DirectoryPickerScreen(
                    onDirectorySelected = { uri, path ->
                        val resultIntent = Intent().apply {
                            putExtra("directory_uri", uri.toString())
                            putExtra("directory_path", path)
                        }
                        setResult(Activity.RESULT_OK, resultIntent)
                        finish()
                    },
                    onCancel = {
                        setResult(Activity.RESULT_CANCELED)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun DirectoryPickerScreen(
    onDirectorySelected: (Uri, String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current

    val directoryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                // Tomar permisos persistentes
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )

                val path = getDirectoryPathFromUri(uri)
                if (path != null) {
                    onDirectorySelected(uri, path)
                } else {
                    val displayName = getDirectoryDisplayName(uri)
                    onDirectorySelected(uri, displayName)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                val displayName = getDirectoryDisplayName(uri)
                onDirectorySelected(uri, displayName)
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Seleccionar Carpeta de Música",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Text(
                text = "Elige la carpeta donde tienes tu música almacenada",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 32.dp)
            )

            Button(
                onClick = {
                    openFileExplorer(directoryPickerLauncher)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Abrir explorador"
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Abrir Explorador de Archivos")
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(onClick = onCancel) {
                Text("Cancelar")
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Ubicaciones comunes:\n• Música/Music\n• Descargas/Downloads\n• Almacenamiento interno\n• SD Card",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "La app buscará música en formato FLAC, MP3, WAV, M4A, AAC y OGG",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun openFileExplorer(launcher: androidx.activity.result.ActivityResultLauncher<Uri?>) {
    try {
        launcher.launch(null)
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

private fun getDirectoryPathFromUri(uri: Uri): String? {
    return try {
        val docId = DocumentsContract.getTreeDocumentId(uri)
        val split = docId.split(":").toTypedArray()

        when {
            docId.startsWith("primary:") -> {
                // Almacenamiento interno
                Environment.getExternalStorageDirectory().absolutePath + "/" + split[1]
            }
            docId.startsWith("home:") -> {
                // Directorio home
                Environment.getExternalStorageDirectory().absolutePath + "/" + split[1]
            }
            docId.startsWith("raw:") -> {
                // Rutas directas
                split[1]
            }
            else -> {
                // Para otros proveedores, usar el document ID completo
                docId
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

private fun getDirectoryDisplayName(uri: Uri): String {
    return try {
        uri.lastPathSegment?.let { segment ->
            when {
                segment.contains("Music", ignoreCase = true) -> "Música"
                segment.contains("Download", ignoreCase = true) -> "Descargas"
                segment.contains("DCIM", ignoreCase = true) -> "Fotos"
                segment.contains("Document", ignoreCase = true) -> "Documentos"
                segment.contains("audio", ignoreCase = true) -> "Audios"
                segment.contains("VideoGames", ignoreCase = true) -> "Videojuegos"
                segment.contains("OST", ignoreCase = true) -> "Banda Sonora"
                segment.contains("FLAC", ignoreCase = true) -> "Música FLAC"
                else -> segment
            }
        } ?: "Carpeta Seleccionada"
    } catch (e: Exception) {
        "Carpeta de Música"
    }
}