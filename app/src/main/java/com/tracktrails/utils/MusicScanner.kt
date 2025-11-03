package com.tracktrails.utils

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.provider.MediaStore
import android.util.Log
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.domain.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MusicScanner(private val context: Context) {

    suspend fun scanDirectoriesForMusic(directories: List<MusicDirectory>): List<Song> = withContext(Dispatchers.IO) {
        val musicList = mutableListOf<Song>()

        if (directories.isEmpty()) {
            Log.d("MusicScanner", "No hay directorios para escanear")
            return@withContext musicList
        }

        Log.d("MusicScanner", "=== INICIANDO ESCANEO EN ${directories.size} DIRECTORIOS ===")

        directories.forEachIndexed { index, directory ->
            Log.d("MusicScanner", "Directorio $index: '${directory.name}' -> '${directory.path}'")
        }

        // ✅ PRIMERO: Obtener TODAS las canciones del dispositivo
        val allSongs = getAllSongsFromMediaStore()
        Log.d("MusicScanner", "Canciones totales en MediaStore: ${allSongs.size}")

        // ✅ SEGUNDO: Filtrar SOLO las que están en los directorios seleccionados
        val filteredSongs = filterSongsByDirectories(allSongs, directories)
        Log.d("MusicScanner", "Canciones después del filtrado: ${filteredSongs.size}")

        // ✅ TERCERO: Log detallado de lo que se encontró
        if (filteredSongs.isNotEmpty()) {
            Log.d("MusicScanner", "=== CANCIONES ENCONTRADAS ===")
            filteredSongs.forEachIndexed { index, song ->
                Log.d("MusicScanner", "$index: ${song.filePath}")
            }
        } else {
            Log.d("MusicScanner", "=== NO SE ENCONTRARON CANCIONES EN LOS DIRECTORIOS ESPECIFICADOS ===")
            // Log de todas las canciones para debug
            Log.d("MusicScanner", "=== TODAS LAS CANCIONES EN MEDIASTORE ===")
            allSongs.take(10).forEachIndexed { index, song ->
                Log.d("MusicScanner", "$index: ${song.filePath}")
            }
        }

        return@withContext filteredSongs
    }

    private fun getAllSongsFromMediaStore(): List<Song> {
        val musicList = mutableListOf<Song>()
        val contentResolver: ContentResolver = context.contentResolver

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE
        )

        // ✅ SOLO archivos de audio, sin filtros de directorio
        val selection = """
            (${MediaStore.Audio.Media.IS_MUSIC} != 0 
            OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%'
            OR ${MediaStore.Audio.Media.DATA} LIKE '%.flac'
            OR ${MediaStore.Audio.Media.DATA} LIKE '%.mp3'
            OR ${MediaStore.Audio.Media.DATA} LIKE '%.wav'
            OR ${MediaStore.Audio.Media.DATA} LIKE '%.m4a'
            OR ${MediaStore.Audio.Media.DATA} LIKE '%.aac'
            OR ${MediaStore.Audio.Media.DATA} LIKE '%.ogg')
        """.trimIndent()

        try {
            val cursor: Cursor? = contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )

            cursor?.use { c ->
                val idColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val pathColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val mimeTypeColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                while (c.moveToNext()) {
                    val id = c.getLong(idColumn)
                    val title = c.getString(titleColumn) ?: "Unknown Title"
                    val artist = c.getString(artistColumn) ?: "Unknown Artist"
                    val album = c.getString(albumColumn)
                    val duration = c.getLong(durationColumn)
                    val filePath = c.getString(pathColumn)
                    val mimeType = c.getString(mimeTypeColumn)

                    if (!filePath.isNullOrEmpty()) {
                        musicList.add(
                            Song(
                                id = id,
                                filePath = filePath,
                                title = title,
                                artist = artist,
                                duration = duration,
                                album = album
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MusicScanner", "Error obteniendo canciones", e)
        }

        return musicList
    }

    private fun filterSongsByDirectories(allSongs: List<Song>, directories: List<MusicDirectory>): List<Song> {
        return allSongs.filter { song ->
            directories.any { directory ->
                // ✅ VERIFICACIÓN ESTRICTA: La canción debe estar dentro del directorio
                isSongInDirectory(song.filePath, directory.path)
            }
        }
    }

    private fun isSongInDirectory(songPath: String, directoryPath: String): Boolean {
        return try {
            // ✅ NORMALIZAR RUTAS para comparación
            val normalizedSongPath = songPath.lowercase()
            val normalizedDirPath = directoryPath.lowercase()

            // ✅ Diferentes formas de verificar si la canción está en el directorio
            val isInDirectory = when {
                // Caso 1: Ruta absoluta directa
                normalizedSongPath.contains(normalizedDirPath) -> true

                // Caso 2: Directorio relativo en storage/emulated/0
                normalizedSongPath.contains("/storage/emulated/0/$normalizedDirPath") -> true

                // Caso 3: Directorio relativo en sdcard
                normalizedSongPath.contains("/sdcard/$normalizedDirPath") -> true

                // Caso 4: Solo el nombre final del directorio (como fallback)
                else -> {
                    val dirName = normalizedDirPath.split("/").lastOrNull()
                    val songDir = normalizedSongPath.substringBeforeLast("/")
                    dirName != null && songDir.contains(dirName)
                }
            }

            if (isInDirectory) {
                Log.d("MusicScanner", "✅ CANCIÓN EN DIRECTORIO: '$songPath' está en '$directoryPath'")
            }

            isInDirectory
        } catch (e: Exception) {
            Log.e("MusicScanner", "Error verificando directorio", e)
            false
        }
    }

    suspend fun scanDeviceForMusic(): List<Song> = withContext(Dispatchers.IO) {
        return@withContext getAllSongsFromMediaStore()
    }
}