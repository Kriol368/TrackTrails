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

    // ✅ Trackear los directorios actuales para detectar cambios
    var currentDirectories by remember { mutableStateOf<List<MusicDirectory>>(emptyList()) }

    // ✅ NUEVO: Estado para la ubicación actual del usuario
    var userLocation by remember { mutableStateOf<android.location.Location?>(null) }

    // ✅ NUEVO: Inicializar el LocationTracker
    val locationTracker = remember { LocationTracker(context) }

    // ✅ NUEVO: Observar la ubicación actual
    LaunchedEffect(Unit) {
        locationTracker.currentLocation.collect { location ->
            userLocation = location
            Log.d("MapScreen", "📍 Ubicación actualizada: ${location?.latitude}, ${location?.longitude}")
        }
    }

    // ✅ NUEVO: Convertir Location a GeoPoint para el mapa
    val userGeoPoint = remember(userLocation) {
        userLocation?.let { location ->
            GeoPoint(location.latitude, location.longitude)
        }
    }

    // Función para limpiar y guardar canciones CORRECTAMENTE - SIN DUPLICADOS
    suspend fun clearAndSaveSongs(repository: MusicRepository, newSongs: List<Song>) {
        Log.d("MapScreen", "💾 Guardando ${newSongs.size} canciones en BD - EVITANDO DUPLICADOS")

        // ✅ Obtener canciones existentes de la BD
        val existingSongs = repository.getAllSongs()
        Log.d("MapScreen", "📊 Canciones existentes en BD: ${existingSongs.size}")

        // ✅ Crear un mapa de filePath -> Song para búsqueda rápida
        val existingSongsMap = existingSongs.associateBy { it.filePath }

        var newSongsCount = 0
        var skippedSongsCount = 0

        // ✅ Insertar solo canciones que no existen
        newSongs.forEach { newSong ->
            if (existingSongsMap.containsKey(newSong.filePath)) {
                // La canción ya existe, saltar
                skippedSongsCount++
                Log.d("MapScreen", "⏭️ Canción ya existe: ${newSong.title}")
            } else {
                // Insertar nueva canción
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

    // ✅ CORREGIDO: Función para cargar canciones con parámetro opcional
    val loadSongs: (Boolean) -> Unit = { forceRescan ->
        coroutineScope.launch {
            try {
                isLoading = true
                errorMessage = null

                Log.d("MapScreen", "🎵 INICIANDO CARGA DE CANCIONES 🎵")

                // 1. Obtener directorios configurados
                val directories = repository.getAllMusicDirectories()
                Log.d("MapScreen", "📁 Directorios configurados: ${directories.size}")

                // ✅ VERIFICAR SI HAY CAMBIOS EN LOS DIRECTORIOS
                val directoriesChanged = directories != currentDirectories
                currentDirectories = directories

                if (directories.isEmpty()) {
                    errorMessage = "No hay carpetas de música agregadas. Ve a 'Carpetas de Música' para agregar algunas."
                    availableSongs = emptyList()
                    Log.w("MapScreen", "⚠️ No hay directorios configurados")
                } else {
                    // ✅ DECIDIR SI ESCANEAR O NO
                    val existingSongsCount = repository.getAllSongs().size
                    val shouldScan = forceRescan || directoriesChanged || existingSongsCount == 0

                    if (shouldScan) {
                        Log.d("MapScreen", "🔍 Iniciando escaneo (forceRescan: $forceRescan, directoriesChanged: $directoriesChanged, noSongs: ${existingSongsCount == 0})")

                        // 2. Escanear música SOLO de los directorios seleccionados
                        val scanner = MusicScanner(context)
                        val scannedSongs = scanner.scanDirectoriesForMusic(directories)
                        Log.d("MapScreen", "📊 Canciones encontradas en directorios: ${scannedSongs.size}")

                        if (scannedSongs.isEmpty()) {
                            errorMessage = "No se encontraron canciones en las carpetas seleccionadas."
                            availableSongs = emptyList()
                            Log.e("MapScreen", "❌ No se encontraron canciones")
                        } else {
                            // 3. Guardar en BD (evitando duplicados)
                            clearAndSaveSongs(repository, scannedSongs)

                            // 4. Obtener canciones actualizadas
                            availableSongs = repository.getAllSongs()
                            Log.d("MapScreen", "💾 Canciones en BD después del escaneo: ${availableSongs.size}")
                            Log.d("MapScreen", "✅ Canciones cargadas exitosamente")
                        }
                    } else {
                        // ✅ USAR CANCIONES EXISTENTES de la BD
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

    // ✅ CORREGIDO: Cargar canciones al entrar
    LaunchedEffect(Unit) {
        // ✅ Iniciar el seguimiento de ubicación
        locationTracker.startLocationTracking()
        loadSongs(false) // No forzar escaneo la primera vez
    }

    // ✅ Detener el seguimiento cuando se desmonta
    DisposableEffect(Unit) {
        onDispose {
            locationTracker.stopLocationTracking()
        }
    }

    // ✅ CORREGIDO: ESCUCHAR CAMBIOS EN LOS DIRECTORIOS
    LaunchedEffect(repository.getAllMusicDirectories()) {
        val newDirectories = repository.getAllMusicDirectories()
        if (newDirectories != currentDirectories) {
            Log.d("MapScreen", "🔄 Se detectaron cambios en los directorios, re-escaneando...")
            loadSongs(true) // Forzar re-escaneo
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OSMMapView(
            initialLocation = userGeoPoint, // ✅ Pasar la ubicación actual al mapa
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

        // ✅ Mostrar mensaje si está obteniendo la ubicación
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
            onSongSelected = { song ->
                Log.d("MapScreen", "🎯 Canción seleccionada: '${song.title}' - ID: ${song.id}")
                selectedLocation?.let { (lat, lon) ->
                    // ✅ SAVE the street name before clearing variables
                    val streetNameForAssignment = detectedStreetName

                    coroutineScope.launch {
                        try {
                            // ✅ VERIFICACIÓN EXTRA del ID y street name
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

                            Log.d("MapScreen", "🎯 Creando asignación: '${song.title}' (ID: ${song.id}) en '$streetNameForAssignment'")

                            val assignment = StreetAssignment(
                                streetName = streetNameForAssignment, // ✅ Use the saved street name
                                latitude = lat,
                                longitude = lon,
                                songId = song.id
                            )

                            val assignmentId = repository.insertStreetAssignment(assignment)

                            if (assignmentId != -1L) {
                                Log.d("MapScreen", "✅ Asignación creada exitosamente (ID: $assignmentId)")

                                // ✅ VERIFICAR que la asignación se guardó
                                val allAssignments = repository.getAllAssignments()
                                val savedAssignment = allAssignments.find { it.id == assignmentId }
                                if (savedAssignment != null) {
                                    Log.d("MapScreen", "✅ Asignación verificada en BD: ${savedAssignment.streetName} -> Song ID: ${savedAssignment.songId}")
                                    onAssignmentCreated()
                                } else {
                                    Log.e("MapScreen", "❌ Asignación no encontrada en BD después de guardar")
                                    errorMessage = "Error: La asignación no se guardó correctamente."
                                }
                            } else {
                                Log.e("MapScreen", "❌ Error creando asignación en la BD")
                                errorMessage = "Error: No se pudo crear la asignación en la base de datos."
                            }

                        } catch (e: Exception) {
                            errorMessage = "Error al crear asignación: ${e.message}"
                            Log.e("MapScreen", "💥 Error creando asignación", e)
                        } finally {
                            // ✅ CLEAR variables AFTER the assignment is created
                            showSongPicker = false
                            detectedStreetName = null
                            selectedLocation = null
                        }
                    }
                } ?: run {
                    // If selectedLocation is null
                    Log.e("MapScreen", "❌ selectedLocation es null")
                    errorMessage = "Error: La ubicación seleccionada no es válida."
                    showSongPicker = false
                    detectedStreetName = null
                }
            }
        )
    }
}