package com.tracktrails.data.repository

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.tracktrails.data.database.DatabaseHelper
import com.tracktrails.domain.models.MusicDirectory
import com.tracktrails.domain.models.Song
import com.tracktrails.domain.models.StreetAssignment

class MusicRepository(context: Context) {
    private val dbHelper = DatabaseHelper(context)

    private fun getWritableDatabase(): SQLiteDatabase {
        return dbHelper.writableDatabase
    }

    private fun getReadableDatabase(): SQLiteDatabase {
        return dbHelper.readableDatabase
    }

    fun insertOrUpdateStreetAssignment(assignment: StreetAssignment): Long {
        val db = getWritableDatabase()

        val existingAssignment = getAssignmentByStreetName(assignment.streetName)

        return if (existingAssignment != null) {
            val values = ContentValues().apply {
                put(DatabaseHelper.COLUMN_SONG_FILE_PATH, assignment.songFilePath)
                put(DatabaseHelper.COLUMN_LATITUDE, assignment.latitude)
                put(DatabaseHelper.COLUMN_LONGITUDE, assignment.longitude)
                put(DatabaseHelper.COLUMN_DATE_CREATED, assignment.dateCreated)
            }

            val rowsAffected = db.update(
                DatabaseHelper.TABLE_STREET_ASSIGNMENTS,
                values,
                "${DatabaseHelper.COLUMN_STREET_NAME} = ?",
                arrayOf(assignment.streetName)
            )

            if (rowsAffected > 0) {
                existingAssignment.id
            } else {
                -1L
            }
        } else {
            val values = ContentValues().apply {
                put(DatabaseHelper.COLUMN_STREET_NAME, assignment.streetName)
                put(DatabaseHelper.COLUMN_LATITUDE, assignment.latitude)
                put(DatabaseHelper.COLUMN_LONGITUDE, assignment.longitude)
                put(DatabaseHelper.COLUMN_SONG_FILE_PATH, assignment.songFilePath)
                put(DatabaseHelper.COLUMN_DATE_CREATED, assignment.dateCreated)
            }

            val result = db.insert(DatabaseHelper.TABLE_STREET_ASSIGNMENTS, null, values)
            result
        }
    }

    fun getAssignmentByStreetName(streetName: String): StreetAssignment? {
        val db = getReadableDatabase()
        val cursor: Cursor = db.query(
            DatabaseHelper.TABLE_STREET_ASSIGNMENTS,
            null,
            "${DatabaseHelper.COLUMN_STREET_NAME} = ?",
            arrayOf(streetName),
            null, null, null
        )

        return cursor.use {
            if (it.moveToFirst()) {
                cursorToAssignment(it)
            } else {
                null
            }
        }
    }

    fun getAssignmentsBySongFilePath(filePath: String): List<StreetAssignment> {
        val assignments = mutableListOf<StreetAssignment>()
        val db = getReadableDatabase()
        val cursor: Cursor = db.query(
            DatabaseHelper.TABLE_STREET_ASSIGNMENTS,
            null,
            "${DatabaseHelper.COLUMN_SONG_FILE_PATH} = ?",
            arrayOf(filePath),
            null, null, null
        )

        cursor.use { c ->
            while (c.moveToNext()) {
                assignments.add(cursorToAssignment(c))
            }
        }
        return assignments
    }

    fun getAllAssignments(): List<StreetAssignment> {
        val assignments = mutableListOf<StreetAssignment>()
        val db = getReadableDatabase()
        val cursor: Cursor = db.query(
            DatabaseHelper.TABLE_STREET_ASSIGNMENTS,
            null, null, null, null, null, "${DatabaseHelper.COLUMN_DATE_CREATED} DESC"
        )

        cursor.use { c ->
            while (c.moveToNext()) {
                assignments.add(cursorToAssignment(c))
            }
        }
        return assignments
    }

    fun deleteAssignment(assignmentId: Long): Boolean {
        val db = getWritableDatabase()
        return db.delete(
            DatabaseHelper.TABLE_STREET_ASSIGNMENTS,
            "${DatabaseHelper.COLUMN_ASSIGNMENT_ID} = ?",
            arrayOf(assignmentId.toString())
        ) > 0
    }

    private fun cursorToAssignment(cursor: Cursor): StreetAssignment {
        return StreetAssignment(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ASSIGNMENT_ID)),
            streetName = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_STREET_NAME)),
            latitude = cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_LATITUDE)),
            longitude = cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_LONGITUDE)),
            songFilePath = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_SONG_FILE_PATH)),
            dateCreated = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DATE_CREATED))
        )
    }

    fun insertOrUpdateSong(song: Song): Long {
        val db = getWritableDatabase()

        val existingSong = getSongByFilePath(song.filePath)

        return if (existingSong != null) {
            val values = ContentValues().apply {
                put(DatabaseHelper.COLUMN_TITLE, song.title)
                put(DatabaseHelper.COLUMN_ARTIST, song.artist)
                put(DatabaseHelper.COLUMN_DURATION, song.duration)
                put(DatabaseHelper.COLUMN_ALBUM, song.album)
            }

            val rowsAffected = db.update(
                DatabaseHelper.TABLE_SONGS,
                values,
                "${DatabaseHelper.COLUMN_FILE_PATH} = ?",
                arrayOf(song.filePath)
            )

            if (rowsAffected > 0) {
                existingSong.id
            } else {
                -1L
            }
        } else {
            val values = ContentValues().apply {
                put(DatabaseHelper.COLUMN_FILE_PATH, song.filePath)
                put(DatabaseHelper.COLUMN_TITLE, song.title)
                put(DatabaseHelper.COLUMN_ARTIST, song.artist)
                put(DatabaseHelper.COLUMN_DURATION, song.duration)
                put(DatabaseHelper.COLUMN_ALBUM, song.album)
            }

            val result = db.insert(DatabaseHelper.TABLE_SONGS, null, values)
            result
        }
    }

    fun getAllSongs(): List<Song> {
        val songs = mutableListOf<Song>()
        val db = getReadableDatabase()
        val cursor: Cursor = db.query(
            DatabaseHelper.TABLE_SONGS,
            null, null, null, null, null, null
        )

        cursor.use { c ->
            while (c.moveToNext()) {
                songs.add(cursorToSong(c))
            }
        }
        return songs
    }

    fun getSongByFilePath(filePath: String): Song? {
        val db = getReadableDatabase()
        val cursor: Cursor = db.query(
            DatabaseHelper.TABLE_SONGS,
            null,
            "${DatabaseHelper.COLUMN_FILE_PATH} = ?",
            arrayOf(filePath),
            null, null, null
        )

        return cursor.use {
            if (it.moveToFirst()) {
                cursorToSong(it)
            } else {
                null
            }
        }
    }

    fun deleteSongByFilePath(filePath: String): Boolean {
        val db = getWritableDatabase()
        return db.delete(
            DatabaseHelper.TABLE_SONGS,
            "${DatabaseHelper.COLUMN_FILE_PATH} = ?",
            arrayOf(filePath)
        ) > 0
    }

    private fun cursorToSong(cursor: Cursor): Song {
        return Song(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_SONG_ID)),
            filePath = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_FILE_PATH)),
            title = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_TITLE)),
            artist = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ARTIST)),
            duration = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DURATION)),
            album = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ALBUM))
        )
    }

    fun insertMusicDirectory(directory: MusicDirectory): Long {
        val db = getWritableDatabase()
        val values = ContentValues().apply {
            put(DatabaseHelper.COLUMN_DIRECTORY_PATH, directory.path)
            put(DatabaseHelper.COLUMN_DIRECTORY_NAME, directory.name)
            put(DatabaseHelper.COLUMN_DATE_ADDED, directory.dateAdded)
        }
        return db.insert(DatabaseHelper.TABLE_MUSIC_DIRECTORIES, null, values)
    }

    fun getAllMusicDirectories(): List<MusicDirectory> {
        val directories = mutableListOf<MusicDirectory>()
        val db = getReadableDatabase()
        val cursor: Cursor = db.query(
            DatabaseHelper.TABLE_MUSIC_DIRECTORIES,
            null, null, null, null, null, "${DatabaseHelper.COLUMN_DATE_ADDED} DESC"
        )

        cursor.use { c ->
            while (c.moveToNext()) {
                directories.add(cursorToDirectory(c))
            }
        }
        return directories
    }

    fun deleteMusicDirectory(directoryId: Long): Boolean {
        val db = getWritableDatabase()
        return db.delete(
            DatabaseHelper.TABLE_MUSIC_DIRECTORIES,
            "${DatabaseHelper.COLUMN_DIRECTORY_ID} = ?",
            arrayOf(directoryId.toString())
        ) > 0
    }

    private fun cursorToDirectory(cursor: Cursor): MusicDirectory {
        return MusicDirectory(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DIRECTORY_ID)),
            path = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DIRECTORY_PATH)),
            name = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DIRECTORY_NAME)),
            dateAdded = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DATE_ADDED))
        )
    }

    fun clearAllSongs() {
        val db = getWritableDatabase()
        db.delete(DatabaseHelper.TABLE_SONGS, null, null)
    }

    fun clearAllAssignments() {
        val db = getWritableDatabase()
        db.delete(DatabaseHelper.TABLE_STREET_ASSIGNMENTS, null, null)
    }
}