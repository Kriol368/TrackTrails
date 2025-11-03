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

    // ✅ CORREGIDO - Usar el tipo correcto del launcher
    val directoryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                // ✅ Tomar permisos persistentes
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )

                val path = getDirectoryPathFromUri(uri)
                if (path != null) {
                    onDirectorySelected(uri, path)
                } else {
                    // Fallback: usar el display name
                    val displayName = getDirectoryDisplayName(uri)
                    onDirectorySelected(uri, displayName)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                // Fallback seguro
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

            // Botón para abrir selector de carpetas
            Button(
                onClick = {
                    // ✅ LLAMADA CORREGIDA - Pasar null como parámetro inicial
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

            // Botón cancelar
            TextButton(onClick = onCancel) {
                Text("Cancelar")
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Información sobre ubicaciones comunes
            Text(
                text = "Ubicaciones comunes:\n• Música/Music\n• Descargas/Downloads\n• Almacenamiento interno\n• SD Card",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Información adicional
            Text(
                text = "Selecciona la carpeta que contiene tus archivos de música",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ✅ FUNCIÓN CORREGIDA - Tipo correcto del launcher
private fun openFileExplorer(launcher: androidx.activity.result.ActivityResultLauncher<Uri?>) {
    try {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            // ✅ Flags para permisos persistentes
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }
        launcher.launch(null) // ✅ Pasar null en lugar de intent
    } catch (e: Exception) {
        e.printStackTrace()
        // Fallback: lanzar sin parámetros
        launcher.launch(null)
    }
}

// ✅ Función para obtener la ruta del directorio desde el URI
private fun getDirectoryPathFromUri(uri: Uri): String? {
    return try {
        val docId = DocumentsContract.getTreeDocumentId(uri)
        val split = docId.split(":").toTypedArray()
        when {
            docId.startsWith("primary:") -> {
                Environment.getExternalStorageDirectory().absolutePath + "/" + split[1]
            }
            docId.startsWith("home:") -> {
                Environment.getExternalStorageDirectory().absolutePath + "/" + split[1]
            }
            docId.startsWith("raw:") -> {
                // Para rutas raw como /storage/emulated/0/Music
                split[1]
            }
            else -> {
                // Para content providers u otros almacenamientos
                split.getOrNull(1) ?: uri.lastPathSegment
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

// ✅ Función alternativa para obtener nombre display
private fun getDirectoryDisplayName(uri: Uri): String {
    return try {
        uri.lastPathSegment?.let { segment ->
            when {
                segment.contains("Music", ignoreCase = true) -> "Música"
                segment.contains("Download", ignoreCase = true) -> "Descargas"
                segment.contains("DCIM", ignoreCase = true) -> "Fotos"
                segment.contains("Document", ignoreCase = true) -> "Documentos"
                segment.contains("audio", ignoreCase = true) -> "Audios"
                else -> segment
            }
        } ?: "Carpeta Seleccionada"
    } catch (e: Exception) {
        "Carpeta de Música"
    }
}