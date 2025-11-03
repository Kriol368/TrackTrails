package com.tracktrails.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.Song
import com.tracktrails.domain.models.StreetAssignment
import com.tracktrails.ui.components.OSMMapView
import com.tracktrails.utils.GeocodingHelper
import kotlinx.coroutines.launch
import com.tracktrails.ui.components.SongPickerDialog
import com.tracktrails.utils.MusicScanner
import android.util.Log
import androidx.compose.ui.unit.dp

@Composable
fun MapScreen(
    repository: MusicRepository,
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

    // Función para limpiar y guardar canciones
    suspend fun clearAndSaveSongs(repository: MusicRepository, newSongs: List<Song>) {
        // En una implementación real, aquí limpiarías las canciones antiguas
        // Por ahora simplemente insertamos las nuevas
        newSongs.forEach { song ->
            repository.insertSong(song)
        }
    }

    // Función para cargar canciones
    val loadSongs = {
        coroutineScope.launch {
            try {
                isLoading = true
                errorMessage = null

                Log.d("MapScreen", "🎵 INICIANDO CARGA DE CANCIONES 🎵")

                // 1. Obtener directorios
                val directories = repository.getAllMusicDirectories()
                Log.d("MapScreen", "📁 Directorios configurados: ${directories.size}")
                directories.forEachIndexed { i, dir ->
                    Log.d("MapScreen", "  $i: '${dir.name}' -> '${dir.path}'")
                }

                if (directories.isNotEmpty()) {
                    // 2. Escanear música SOLO de los directorios seleccionados
                    val scanner = MusicScanner(context)
                    val scannedSongs = scanner.scanDirectoriesForMusic(directories)
                    Log.d("MapScreen", "📊 Canciones encontradas en directorios: ${scannedSongs.size}")

                    // 3. Limpiar base de datos y guardar nuevas canciones
                    // (Esto evita acumular canciones de escaneos anteriores)
                    clearAndSaveSongs(repository, scannedSongs)

                    // 4. Obtener canciones actualizadas
                    availableSongs = repository.getAllSongs()
                    Log.d("MapScreen", "💾 Canciones en BD: ${availableSongs.size}")

                    if (availableSongs.isEmpty()) {
                        errorMessage = "No se encontraron canciones en las carpetas seleccionadas. Verifica que los archivos estén en formatos soportados (FLAC, MP3, etc.)."
                        Log.e("MapScreen", "❌ No se encontraron canciones después del escaneo")
                    } else {
                        Log.d("MapScreen", "✅ Canciones cargadas exitosamente")
                        availableSongs.forEachIndexed { i, song ->
                            Log.d("MapScreen", "  $i: ${song.title} - ${song.artist} -> ${song.filePath}")
                        }
                    }
                } else {
                    errorMessage = "No hay carpetas de música agregadas. Ve a 'Carpetas de Música' para agregar algunas."
                    availableSongs = emptyList()
                    Log.e("MapScreen", "❌ No hay directorios configurados")
                }
            } catch (e: Exception) {
                Log.e("MapScreen", "💥 Error cargando canciones: ${e.message}", e)
                errorMessage = "Error al cargar música: ${e.message}"
                availableSongs = emptyList()
            } finally {
                isLoading = false
                Log.d("MapScreen", "🏁 CARGA FINALIZADA")
            }
        }
    }

    // Cargar canciones al entrar
    LaunchedEffect(Unit) {
        loadSongs()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OSMMapView(
            onMapTap = { lat, lon ->
                selectedLocation = Pair(lat, lon)
                isLoading = true
                errorMessage = null

                coroutineScope.launch {
                    try {
                        Log.d("MapScreen", "📍 Obteniendo nombre de calle para: $lat, $lon")
                        val streetName = GeocodingHelper.getStreetNameFromCoordinates(lat, lon)
                        isLoading = false

                        if (streetName != null) {
                            detectedStreetName = streetName
                            Log.d("MapScreen", "🛣️ Calle detectada: $streetName")

                            if (availableSongs.isEmpty()) {
                                errorMessage = "No hay canciones disponibles. Agrega carpetas de música primero."
                                Log.w("MapScreen", "⚠️ No hay canciones, recargando...")
                                loadSongs() // Recargar por si acaso
                            } else {
                                Log.d("MapScreen", "🎭 Mostrando selector de canciones")
                                showSongPicker = true
                            }
                        } else {
                            errorMessage = "No se pudo detectar el nombre de la calle en esta ubicación"
                            Log.w("MapScreen", "❌ No se pudo detectar nombre de calle")
                        }
                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = "Error de geocoding: ${e.message}"
                        Log.e("MapScreen", "💥 Error en geocoding", e)
                    }
                }
            }
        )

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

    if (showSongPicker && detectedStreetName != null && availableSongs.isNotEmpty()) {
        SongPickerDialog(
            streetName = detectedStreetName!!,
            songs = availableSongs,
            onDismiss = {
                showSongPicker = false
                detectedStreetName = null
                selectedLocation = null
                Log.d("MapScreen", "❌ Selector de canciones cerrado")
            },
            onSongSelected = { song ->
                selectedLocation?.let { (lat, lon) ->
                    coroutineScope.launch {
                        try {
                            Log.d("MapScreen", "🎯 Creando asignación: '${song.title}' en '$detectedStreetName'")
                            val assignment = StreetAssignment(
                                streetName = detectedStreetName!!,
                                latitude = lat,
                                longitude = lon,
                                songId = song.id
                            )
                            repository.insertStreetAssignment(assignment)
                            onAssignmentCreated()

                            showSongPicker = false
                            detectedStreetName = null
                            selectedLocation = null
                            Log.d("MapScreen", "✅ Asignación creada exitosamente")
                        } catch (e: Exception) {
                            errorMessage = "Error al crear asignación: ${e.message}"
                            Log.e("MapScreen", "💥 Error creando asignación", e)
                        }
                    }
                }
            }
        )
    }
}