package com.tracktrails.utils

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.domain.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileDescriptor

class MusicScanner(private val context: Context) {

    suspend fun scanDirectoriesForMusic(directories: List<MusicDirectory>): List<Song> = withContext(Dispatchers.IO) {
        val musicList = mutableListOf<Song>()

        if (directories.isEmpty()) {
            Log.d("MusicScanner", "No hay directorios para escanear")
            return@withContext musicList
        }

        Log.d("MusicScanner", "=== ESCANEO REAL CON SAF ===")

        directories.forEachIndexed { index, directory ->
            Log.d("MusicScanner", "🔍 Escaneando directorio $index: '${directory.path}'")

            try {
                val directoryUri = Uri.parse(directory.path)
                Log.d("MusicScanner", "📁 URI del directorio: $directoryUri")

                val songsInDir = scanDirectoryWithSAF(directoryUri)
                musicList.addAll(songsInDir)
                Log.d("MusicScanner", "✅ Encontradas ${songsInDir.size} canciones en '${directory.path}'")

            } catch (e: Exception) {
                Log.e("MusicScanner", "💥 Error escaneando '${directory.path}': ${e.message}", e)
            }
        }

        Log.d("MusicScanner", "=== TOTAL: ${musicList.size} canciones encontradas ===")
        if (musicList.isNotEmpty()) {
            musicList.forEachIndexed { index, song ->
                Log.d("MusicScanner", "$index: '${song.title}' -> ${song.filePath}")
            }
        } else {
            Log.w("MusicScanner", "⚠️ NO SE ENCONTRÓ NINGUNA CANCIÓN")

            // DEBUG: Probar escaneo manual de un directorio conocido
            testManualScan()
        }

        return@withContext musicList
    }

    private fun scanDirectoryWithSAF(directoryUri: Uri): List<Song> {
        val songs = mutableListOf<Song>()
        val contentResolver: ContentResolver = context.contentResolver

        try {
            // ✅ Obtener el document ID del directorio
            val docId = DocumentsContract.getTreeDocumentId(directoryUri)
            Log.d("MusicScanner", "📄 Document ID: $docId")

            // ✅ Construir URI para listar los contenidos del directorio
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(directoryUri, docId)
            Log.d("MusicScanner", "👶 Children URI: $childrenUri")

            // ✅ Consultar los archivos en el directorio
            val cursor: Cursor? = contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null,
                null,
                null
            )

            if (cursor == null) {
                Log.e("MusicScanner", "❌ Cursor es null para: $directoryUri")
                return songs
            }

            cursor.use { c ->
                val idColumn = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameColumn = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeTypeColumn = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)

                Log.d("MusicScanner", "📊 Archivos en directorio: ${c.count}")

                while (c.moveToNext()) {
                    val documentId = c.getString(idColumn)
                    val displayName = c.getString(nameColumn)
                    val mimeType = c.getString(mimeTypeColumn)

                    Log.d("MusicScanner", "📄 Procesando: $displayName (mime: $mimeType)")

                    when {
                        // ✅ Es un directorio - escanear recursivamente
                        mimeType == DocumentsContract.Document.MIME_TYPE_DIR -> {
                            Log.d("MusicScanner", "📁 Subdirectorio: $displayName")
                            val childUri = DocumentsContract.buildDocumentUriUsingTree(directoryUri, documentId)
                            songs.addAll(scanDirectoryWithSAF(childUri))
                        }

                        // ✅ Es un archivo de audio - procesarlo
                        isAudioFile(displayName, mimeType) -> {
                            Log.d("MusicScanner", "🎵 Archivo de audio: $displayName")
                            val song = createSongFromDocument(directoryUri, documentId, displayName)
                            song?.let {
                                songs.add(it)
                                Log.d("MusicScanner", "✅ Añadida: ${song.title}")
                            }
                        }

                        else -> {
                            Log.d("MusicScanner", "❓ Otro tipo: $displayName")
                        }
                    }
                }
            }

        } catch (e: Exception) {
            Log.e("MusicScanner", "💥 Error en scanDirectoryWithSAF: ${e.message}", e)
        }

        return songs
    }

    private fun createSongFromDocument(treeUri: Uri, documentId: String, displayName: String): Song? {
        return try {
            // ✅ Construir URI del documento
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
            Log.d("MusicScanner", "📄 Creando canción desde: $documentUri")

            // ✅ Obtener metadatos del archivo
            val metadata = getAudioMetadataFromUri(documentUri)

            Song(
                id = 0,
                filePath = documentUri.toString(), // Guardamos el URI, no la ruta de archivo
                title = metadata.title ?: displayName.substringBeforeLast("."),
                artist = metadata.artist ?: "Unknown Artist",
                duration = metadata.duration ?: 0L,
                album = metadata.album ?: "Unknown Album"
            )
        } catch (e: Exception) {
            Log.e("MusicScanner", "Error creando song desde documento: $displayName", e)
            // ✅ FALLBACK: información básica
            Song(
                id = 0,
                filePath = "content://$documentId", // Fallback URI
                title = displayName.substringBeforeLast("."),
                artist = "Unknown Artist",
                duration = 0L,
                album = "Unknown Album"
            )
        }
    }

    private fun getAudioMetadataFromUri(uri: Uri): AudioMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            // ✅ Para URIs de DocumentsContract, necesitamos usar FileDescriptor
            val parcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            parcelFileDescriptor?.use { pfd ->
                val fileDescriptor: FileDescriptor = pfd.fileDescriptor
                retriever.setDataSource(fileDescriptor)

                AudioMetadata(
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                    duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                )
            } ?: AudioMetadata()
        } catch (e: Exception) {
            Log.w("MusicScanner", "No se pudieron obtener metadatos para: $uri - ${e.message}")
            AudioMetadata()
        } finally {
            retriever.release()
        }
    }

    private fun isAudioFile(displayName: String, mimeType: String?): Boolean {
        val audioExtensions = arrayOf(
            ".mp3", ".flac", ".wav", ".m4a", ".aac", ".ogg",
            ".opus", ".3gp", ".amr", ".mid", ".midi"
        )

        val audioMimeTypes = arrayOf(
            "audio/mpeg", "audio/flac", "audio/wav", "audio/mp4", "audio/aac",
            "audio/ogg", "audio/opus", "audio/3gpp", "audio/amr", "audio/midi"
        )

        val fileName = displayName.lowercase()

        // ✅ Verificar por extensión
        val isAudioByExtension = audioExtensions.any { fileName.endsWith(it) }

        // ✅ Verificar por MIME type
        val isAudioByMime = mimeType?.startsWith("audio/") == true ||
                audioMimeTypes.any { mimeType == it }

        val isAudio = isAudioByExtension || isAudioByMime
        if (isAudio) {
            Log.d("MusicScanner", "🔊 Archivo de audio confirmado: $displayName")
        }

        return isAudio
    }

    private fun testManualScan() {
        Log.d("MusicScanner", "🔍 TEST MANUAL: Verificando directorios comunes...")

        // Probar algunos directorios comunes
        val commonDirs = listOf(
            "Music",
            "Downloads",
            "DCIM",
            "Documents",
            "Audio"
        )

        commonDirs.forEach { dir ->
            Log.d("MusicScanner", "📁 Probando acceso a: $dir")
        }
    }

    private data class AudioMetadata(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val duration: Long? = null
    )

    // ✅ Función auxiliar para debug
    suspend fun debugMediaStore(): List<Song> = withContext(Dispatchers.IO) {
        val musicList = mutableListOf<Song>()
        val contentResolver: ContentResolver = context.contentResolver

        val projection = arrayOf(
            android.provider.MediaStore.Audio.Media._ID,
            android.provider.MediaStore.Audio.Media.TITLE,
            android.provider.MediaStore.Audio.Media.ARTIST,
            android.provider.MediaStore.Audio.Media.ALBUM,
            android.provider.MediaStore.Audio.Media.DURATION,
            android.provider.MediaStore.Audio.Media.DATA,
            android.provider.MediaStore.Audio.Media.MIME_TYPE
        )

        try {
            val cursor: Cursor? = contentResolver.query(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null, // Sin filtros
                null,
                null
            )

            Log.d("MusicScanner", "🎵 DEBUG MediaStore - Cursor count: ${cursor?.count ?: 0}")

            cursor?.use { c ->
                while (c.moveToNext()) {
                    val title = c.getString(c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.TITLE)) ?: "Unknown"
                    val path = c.getString(c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DATA)) ?: "Unknown"
                    Log.d("MusicScanner", "🎵 MediaStore: $title -> $path")
                }
            }
        } catch (e: Exception) {
            Log.e("MusicScanner", "💥 Error en debugMediaStore", e)
        }

        return@withContext musicList
    }
}