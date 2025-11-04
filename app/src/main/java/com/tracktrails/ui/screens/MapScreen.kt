package com.tracktrails.ui.screens

import android.util.Log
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
import androidx.compose.ui.unit.dp
import com.tracktrails.data.repository.MusicRepository
import com.tracktrails.domain.models.Song
import com.tracktrails.domain.models.StreetAssignment
import com.tracktrails.ui.components.OSMMapView
import com.tracktrails.utils.GeocodingHelper
import com.tracktrails.utils.MusicScanner
import kotlinx.coroutines.launch
import com.tracktrails.ui.components.SongPickerDialog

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

    // Función para limpiar y guardar canciones CORRECTAMENTE
    suspend fun clearAndSaveSongs(repository: MusicRepository, newSongs: List<Song>) {
        Log.d("MapScreen", "💾 Guardando ${newSongs.size} canciones en BD")

        // ✅ ESTRATEGIA SIMPLE: Insertar solo si no existen
        val existingSongs = repository.getAllSongs()

        newSongs.forEach { newSong ->
            val exists = existingSongs.any { it.filePath == newSong.filePath }
            if (!exists) {
                val newId = repository.insertSong(newSong)
                Log.d("MapScreen", "➕ Nueva canción insertada: ${newSong.title} (ID: $newId)")
            } else {
                Log.d("MapScreen", "⏭️ Canción ya existe: ${newSong.title}")
            }
        }

        Log.d("MapScreen", "✅ BD actualizada")
    }

    // Función para cargar canciones SOLO de directorios seleccionados
    val loadSongs = {
        coroutineScope.launch {
            try {
                isLoading = true
                errorMessage = null

                Log.d("MapScreen", "🎵 INICIANDO CARGA DE CANCIONES 🎵")

                // 1. Obtener directorios configurados
                val directories = repository.getAllMusicDirectories()
                Log.d("MapScreen", "📁 Directorios configurados: ${directories.size}")
                directories.forEachIndexed { i, dir ->
                    Log.d("MapScreen", "  $i: '${dir.name}' -> '${dir.path}'")
                }

                if (directories.isEmpty()) {
                    errorMessage = "No hay carpetas de música agregadas. Ve a 'Carpetas de Música' para agregar algunas."
                    availableSongs = emptyList()
                    Log.w("MapScreen", "⚠️ No hay directorios configurados")
                } else {
                    // 2. Escanear música SOLO de los directorios seleccionados
                    val scanner = MusicScanner(context)
                    Log.d("MapScreen", "🔍 Iniciando escaneo real con SAF...")
                    val scannedSongs = scanner.scanDirectoriesForMusic(directories)
                    Log.d("MapScreen", "📊 Canciones encontradas en directorios: ${scannedSongs.size}")

                    if (scannedSongs.isEmpty()) {
                        // ✅ DEBUG: Probar MediaStore
                        Log.d("MapScreen", "🔍 Probando MediaStore...")
                        val mediaStoreSongs = scanner.debugMediaStore()

                        errorMessage = """
                            No se encontraron canciones en las carpetas seleccionadas.
                            
                            Directorios configurados:
                            ${directories.joinToString("\n") { "• ${it.name} -> ${it.path}" }}
                            
                            MediaStore encontró: ${mediaStoreSongs.size} canciones
                            
                            Posibles soluciones:
                            1. Espera a que Android indexe los archivos
                            2. Reinicia el dispositivo
                            3. Usa una app de gestión de archivos para escanear medios
                        """.trimIndent()
                        availableSongs = emptyList()
                        Log.e("MapScreen", "❌ No se encontraron canciones")
                    } else {
                        // 3. Guardar en BD
                        clearAndSaveSongs(repository, scannedSongs)

                        // 4. Obtener canciones actualizadas
                        availableSongs = repository.getAllSongs()
                        Log.d("MapScreen", "💾 Canciones en BD: ${availableSongs.size}")
                        Log.d("MapScreen", "✅ Canciones cargadas exitosamente")

                        // Mostrar información de las canciones encontradas
                        availableSongs.take(5).forEachIndexed { index, song ->
                            Log.d("MapScreen", "🎵 Canción $index: ${song.title} - ${song.artist}")
                        }
                    }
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
                                errorMessage = "No hay canciones disponibles. Recargando..."
                                Log.w("MapScreen", "⚠️ No hay canciones, recargando...")
                                loadSongs() // Recargar por si acaso
                            } else {
                                Log.d("MapScreen", "🎭 Mostrando selector con ${availableSongs.size} canciones")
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