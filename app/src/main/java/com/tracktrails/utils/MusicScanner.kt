package com.tracktrails.utils

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.provider.MediaStore
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.domain.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MusicScanner(private val context: Context) {

    suspend fun scanDirectoriesForMusic(directories: List<MusicDirectory>): List<Song> = withContext(Dispatchers.IO) {
        val musicList = mutableListOf<Song>()
        val contentResolver: ContentResolver = context.contentResolver

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA
        )

        // Build selection to only include files from selected directories
        val selectionBuilder = StringBuilder("${MediaStore.Audio.Media.IS_MUSIC} != 0")

        if (directories.isNotEmpty()) {
            selectionBuilder.append(" AND (")
            directories.forEachIndexed { index, directory ->
                if (index > 0) selectionBuilder.append(" OR ")
                selectionBuilder.append("${MediaStore.Audio.Media.DATA} LIKE ?")
            }
            selectionBuilder.append(")")
        }

        val selectionArgs = directories.map { "${it.path}%" }.toTypedArray()

        val cursor: Cursor? = contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selectionBuilder.toString(),
            selectionArgs,
            MediaStore.Audio.Media.TITLE + " ASC"
        )

        cursor?.use { c ->
            val idColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val pathColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

            while (c.moveToNext()) {
                val id = c.getLong(idColumn)
                val title = c.getString(titleColumn) ?: "Unknown Title"
                val artist = c.getString(artistColumn) ?: "Unknown Artist"
                val album = c.getString(albumColumn)
                val duration = c.getLong(durationColumn)
                val filePath = c.getString(pathColumn)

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

        return@withContext musicList
    }

    // Keep the old method for backward compatibility
    suspend fun scanDeviceForMusic(): List<Song> = withContext(Dispatchers.IO) {
        scanDirectoriesForMusic(emptyList())
    }
}