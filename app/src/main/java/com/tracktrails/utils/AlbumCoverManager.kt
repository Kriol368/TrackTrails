package com.tracktrails.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.graphics.scale
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AlbumCoverManager(private val context: Context) {

    private val memoryCache = mutableMapOf<String, Bitmap>()
    private val cacheDir = File(context.cacheDir, "folder_covers")

    init {
        cacheDir.mkdirs()
    }


    suspend fun getCoverForSong(songFilePath: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val songUri = songFilePath.toUri()
            val songCover = extractCoverFromSong(songUri)
            if (songCover != null) {
                return@withContext createThumbnail(songCover, 256, 256)
            }

            val folderUri = getFolderUriFromSongPath(songFilePath) ?: return@withContext null

            findAndExtractCoverFromFolder(folderUri)?.let { cover ->
                createThumbnail(cover, 256, 256)
            }

        } catch (_: Exception) {
            null
        }
    }

    private fun extractCoverFromSong(songUri: Uri): Bitmap? {
        return try {
            val retriever = MediaMetadataRetriever()
            try {
                context.contentResolver.openFileDescriptor(songUri, "r")?.use { pfd ->
                    retriever.setDataSource(pfd.fileDescriptor)
                    val picture = retriever.embeddedPicture
                    picture?.let { bytes ->
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                }
            } finally {
                retriever.release()
            }
        } catch (_: Exception) {
            null
        }
    }


    private suspend fun findAndExtractCoverFromFolder(folderUri: Uri): Bitmap? =
        withContext(Dispatchers.IO) {
            findFirstAudioFileInFolder(folderUri)?.let { firstSongUri ->
                extractCoverFromSong(firstSongUri)
            }
        }


    private suspend fun findFirstAudioFileInFolder(folderUri: Uri): Uri? =
        withContext(Dispatchers.IO) {
            return@withContext try {
                context.contentResolver

                val musicScanner = MusicScanner(context)
                val tempDir = com.tracktrails.domain.models.MusicDirectory(
                    path = folderUri.toString(),
                    name = "temp"
                )

                val songs = musicScanner.scanDirectoriesForMusic(listOf(tempDir))
                songs.firstOrNull()?.filePath?.toUri()

            } catch (_: Exception) {
                null
            }
        }


    private fun getFolderUriFromSongPath(songPath: String): Uri? {
        return try {
            val uri = songPath.toUri()
            val pathString = uri.toString()

            val lastSlashIndex = pathString.lastIndexOf('/')
            if (lastSlashIndex > 0) {
                val folderPath = pathString.take(lastSlashIndex)
                folderPath.toUri()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun createThumbnail(bitmap: Bitmap, width: Int, height: Int): Bitmap {
        return bitmap.scale(width, height)
    }

    fun clearCache() {
        cacheDir.listFiles()?.forEach { it.delete() }
        memoryCache.clear()
    }
}