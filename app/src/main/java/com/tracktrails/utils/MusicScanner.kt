package com.tracktrails.utils

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.domain.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileDescriptor

class MusicScanner(private val context: Context) {

    suspend fun scanDirectoriesForMusic(directories: List<MusicDirectory>): List<Song> =
        withContext(Dispatchers.IO) {
            val musicList = mutableListOf<Song>()

            if (directories.isEmpty()) {
                return@withContext musicList
            }

            directories.forEach { directory ->
                try {
                    val directoryUri = directory.path.toUri()
                    val songsInDir = scanDirectoryTree(directoryUri)
                    musicList.addAll(songsInDir)
                } catch (e: Exception) {
                    Log.e("MusicScanner", "Error scanning directory", e)
                }
            }

            return@withContext musicList
        }

    private fun scanDirectoryTree(treeUri: Uri): List<Song> {
        val songs = mutableListOf<Song>()

        try {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            scanDirectoryRecursive(treeUri, rootUri, songs)
        } catch (e: Exception) {
            Log.e("MusicScanner", "Error starting tree scan", e)
        }

        return songs
    }

    private fun scanDirectoryRecursive(treeUri: Uri, directoryUri: Uri, songs: MutableList<Song>) {
        val contentResolver: ContentResolver = context.contentResolver

        try {
            val docId = DocumentsContract.getDocumentId(directoryUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)

            val cursor: Cursor? = contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null,
                null,
                null
            )

            cursor?.use { c ->
                if (!c.moveToFirst()) {
                    return
                }

                val idColumn =
                    c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameColumn =
                    c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeTypeColumn =
                    c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)

                do {
                    val documentId = c.getString(idColumn)
                    val displayName = c.getString(nameColumn)
                    val mimeType = c.getString(mimeTypeColumn)

                    if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val childUri =
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                        scanDirectoryRecursive(treeUri, childUri, songs)
                    } else if (isAudioFile(displayName, mimeType)) {
                        val song = createSongFromDocument(treeUri, documentId, displayName)
                        song?.let { songs.add(it) }
                    }
                } while (c.moveToNext())
            }

        } catch (e: Exception) {
            Log.e("MusicScanner", "Error scanning folder", e)
        }
    }

    private fun createSongFromDocument(
        treeUri: Uri,
        documentId: String,
        displayName: String
    ): Song? {
        return try {
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
            val metadata = getAudioMetadataFromUri(documentUri)

            Song(
                id = 0,
                filePath = documentUri.toString(),
                title = metadata.title ?: displayName.substringBeforeLast("."),
                artist = metadata.artist ?: "Unknown Artist",
                duration = metadata.duration ?: 0L,
                album = metadata.album ?: "Unknown Album"
            )
        } catch (_: Exception) {
            Song(
                id = 0,
                filePath = "content://$documentId",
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
            val parcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            parcelFileDescriptor?.use { pfd ->
                val fileDescriptor: FileDescriptor = pfd.fileDescriptor
                retriever.setDataSource(fileDescriptor)

                AudioMetadata(
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                    duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()
                )
            } ?: AudioMetadata()
        } catch (_: Exception) {
            AudioMetadata()
        } finally {
            retriever.release()
        }
    }

    private fun isAudioFile(displayName: String, mimeType: String?): Boolean {
        val audioExtensions = arrayOf(
            ".mp3", ".flac", ".wav", ".m4a", ".aac", ".ogg",
            ".opus", ".3gp", ".amr", ".mid", ".midi", ".aiff",
            ".alac", ".dsd", ".pcm", ".wma", ".mka", ".ac3"
        )

        val audioMimeTypes = arrayOf(
            "audio/mpeg", "audio/flac", "audio/wav", "audio/mp4", "audio/aac",
            "audio/ogg", "audio/opus", "audio/3gpp", "audio/amr", "audio/midi",
            "audio/x-aiff", "audio/x-alac", "audio/x-dsd", "audio/x-pcm",
            "audio/x-ms-wma", "audio/x-matroska", "audio/ac3"
        )

        val fileName = displayName.lowercase()

        val isAudioByExtension = audioExtensions.any { fileName.endsWith(it) }
        val isAudioByMime = mimeType?.startsWith("audio/") == true ||
                audioMimeTypes.any { mimeType.equals(it, ignoreCase = true) }

        return isAudioByExtension || isAudioByMime
    }

    private data class AudioMetadata(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val duration: Long? = null
    )
}