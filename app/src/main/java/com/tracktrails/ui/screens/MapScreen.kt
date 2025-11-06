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
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.domain.models.Song
import com.tracktrails.domain.models.StreetAssignment
import com.tracktrails.ui.components.OSMMapView
import com.tracktrails.utils.GeocodingHelper
import com.tracktrails.utils.MusicScanner
import kotlinx.coroutines.launch
import com.tracktrails.ui.components.SongPickerDialog
import org.osmdroid.util.GeoPoint
import com.tracktrails.service.LocationTracker
import androidx.compose.runtime.DisposableEffect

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

    var currentDirectories by remember { mutableStateOf<List<MusicDirectory>>(emptyList()) }

    var userLocation by remember { mutableStateOf<android.location.Location?>(null) }

    val locationTracker = remember { LocationTracker(context) }

    LaunchedEffect(Unit) {
        locationTracker.currentLocation.collect { location ->
            userLocation = location
            Log.d("MapScreen", "📍 Ubicación actualizada: ${location?.latitude}, ${location?.longitude}")
        }
    }

    val userGeoPoint = remember(userLocation) {
        userLocation?.let { location ->
            GeoPoint(location.latitude, location.longitude)
        }
    }

    suspend fun clearAndSaveSongs(repository: MusicRepository, newSongs: List<Song>) {
        Log.d("MapScreen", "💾 Guardando ${newSongs.size} canciones en BD - EVITANDO DUPLICADOS")

        val existingSongs = repository.getAllSongs()
        Log.d("MapScreen", "📊 Canciones existentes en BD: ${existingSongs.size}")

        val existingSongsMap = existingSongs.associateBy { it.filePath }

        var newSongsCount = 0
        var skippedSongsCount = 0

        newSongs.forEach { newSong ->
            if (existingSongsMap.containsKey(newSong.filePath)) {
                skippedSongsCount++
                Log.d("MapScreen", "⏭️ Canción ya existe: ${newSong.title}")
            } else {
                val newId = repository.insertSong(newSong)
                if (newId != -1L) {
                    newSongsCount++
                    Log.d("MapScreen", "➕ Nueva canción insertada: ${newSong.title} (ID: $newId)")
                } else {
                    Log.e("MapScreen", "❌ Error insertando canción: ${newSong.title}")
                }
            }
        }

        Log.d("MapScreen", "✅ BD actualizada - Nuevas: $newSongsCount, Saltadas: $skippedSongsCount")
    }

    val loadSongs: (Boolean) -> Unit = { forceRescan ->
        coroutineScope.launch {
            try {
                isLoading = true
                errorMessage = null

                Log.d("MapScreen", "🎵 INICIANDO CARGA DE CANCIONES 🎵")

                val directories = repository.getAllMusicDirectories()
                Log.d("MapScreen", "📁 Directorios configurados: ${directories.size}")

                val directoriesChanged = directories != currentDirectories
                currentDirectories = directories

                if (directories.isEmpty()) {
                    errorMessage = "No hay carpetas de música agregadas. Ve a 'Carpetas de Música' para agregar algunas."
                    availableSongs = emptyList()
                    Log.w("MapScreen", "⚠️ No hay directorios configurados")
                } else {
                    val existingSongsCount = repository.getAllSongs().size
                    val shouldScan = forceRescan || directoriesChanged || existingSongsCount == 0

                    if (shouldScan) {
                        Log.d("MapScreen", "🔍 Iniciando escaneo (forceRescan: $forceRescan, directoriesChanged: $directoriesChanged, noSongs: ${existingSongsCount == 0})")

                        val scanner = MusicScanner(context)
                        val scannedSongs = scanner.scanDirectoriesForMusic(directories)
                        Log.d("MapScreen", "📊 Canciones encontradas en directorios: ${scannedSongs.size}")

                        if (scannedSongs.isEmpty()) {
                            errorMessage = "No se encontraron canciones en las carpetas seleccionadas."
                            availableSongs = emptyList()
                            Log.e("MapScreen", "❌ No se encontraron canciones")
                        } else {
                            clearAndSaveSongs(repository, scannedSongs)

                            availableSongs = repository.getAllSongs()
                            Log.d("MapScreen", "💾 Canciones en BD después del escaneo: ${availableSongs.size}")
                            Log.d("MapScreen", "✅ Canciones cargadas exitosamente")
                        }
                    } else {
                        availableSongs = repository.getAllSongs()
                        Log.d("MapScreen", "📊 Usando ${availableSongs.size} canciones existentes de la BD")
                        Log.d("MapScreen", "✅ Canciones cargadas desde BD (sin re-escaneo)")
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

    LaunchedEffect(Unit) {
        locationTracker.startLocationTracking()
        loadSongs(false)
    }

    DisposableEffect(Unit) {
        onDispose {
            locationTracker.stopLocationTracking()
        }
    }

    LaunchedEffect(repository.getAllMusicDirectories()) {
        val newDirectories = repository.getAllMusicDirectories()
        if (newDirectories != currentDirectories) {
            Log.d("MapScreen", "🔄 Se detectaron cambios en los directorios, re-escaneando...")
            loadSongs(true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OSMMapView(
            initialLocation = userGeoPoint,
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
                                loadSongs(true) // Recargar forzando escaneo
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

        if (userLocation == null && !isLoading) {
            Text(
                text = "Obteniendo tu ubicación...",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                color = MaterialTheme.colorScheme.primary,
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
                selectedLocation = null
                Log.d("MapScreen", "❌ Selector de canciones cerrado")
            },
// En MapScreen.kt - modificar SOLO el bloque onSongSelected:
            onSongSelected = { song ->
                Log.d("MapScreen", "🎯 Canción seleccionada: '${song.title}' - ID: ${song.id}")
                selectedLocation?.let { (lat, lon) ->
                    val streetNameForAssignment = detectedStreetName

                    coroutineScope.launch {
                        try {
                            if (song.id == 0L) {
                                Log.e("MapScreen", "❌ ERROR CRÍTICO: Song ID es 0 para: ${song.title}")
                                errorMessage = "Error: La canción no tiene un ID válido. Recarga las canciones."
                                return@launch
                            }

                            if (streetNameForAssignment == null) {
                                Log.e("MapScreen", "❌ ERROR: Street name es null")
                                errorMessage = "Error: No se pudo detectar el nombre de la calle."
                                return@launch
                            }

                            Log.d("MapScreen", "🎯 Creando/Actualizando asignación: '${song.title}' en '$streetNameForAssignment'")

                            val assignment = StreetAssignment(
                                streetName = streetNameForAssignment,
                                latitude = lat,
                                longitude = lon,
                                songId = song.id
                            )

                            // ⚠️ CAMBIO IMPORTANTE: Usar la nueva función que sobrescribe automáticamente
                            val assignmentId = repository.insertOrUpdateStreetAssignment(assignment)

                            if (assignmentId != -1L) {
                                Log.d("MapScreen", "✅ Asignación guardada exitosamente (ID: $assignmentId)")

                                // Verificar que se guardó correctamente
                                val savedAssignment = repository.getAssignmentByStreetName(streetNameForAssignment)
                                if (savedAssignment != null && savedAssignment.songId == song.id) {
                                    Log.d("MapScreen", "✅ Asignación verificada: '${savedAssignment.streetName}' -> '${song.title}'")
                                    onAssignmentCreated()

                                    // ⚠️ MENSAJE INFORMATIVO: Mostrar si fue creación o actualización
                                    val existingSong = repository.getAllSongs().find { it.id == savedAssignment.songId }
                                    if (existingSong != null) {
                                        // Podrías mostrar un Toast o mensaje indicando que se actualizó
                                        Log.d("MapScreen", "🔄 Asignación actualizada para: $streetNameForAssignment")
                                    }
                                } else {
                                    Log.e("MapScreen", "❌ Asignación no encontrada o incorrecta después de guardar")
                                    errorMessage = "Error: La asignación no se guardó correctamente."
                                }
                            } else {
                                Log.e("MapScreen", "❌ Error guardando asignación en la BD")
                                errorMessage = "Error: No se pudo guardar la asignación en la base de datos."
                            }

                        } catch (e: Exception) {
                            errorMessage = "Error al crear asignación: ${e.message}"
                            Log.e("MapScreen", "💥 Error creando asignación", e)
                        } finally {
                            showSongPicker = false
                            detectedStreetName = null
                            selectedLocation = null
                        }
                    }
                } ?: run {
                    Log.e("MapScreen", "❌ selectedLocation es null")
                    errorMessage = "Error: La ubicación seleccionada no es válida."
                    showSongPicker = false
                    detectedStreetName = null
                }
            }        )
    }
}