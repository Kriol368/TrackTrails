package com.tracktrails.data.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "tracktrails.db"
        const val DATABASE_VERSION = 1  // ⚠️ Volvemos a la versión 1

        const val TABLE_SONGS = "songs"
        const val COLUMN_SONG_ID = "id"
        const val COLUMN_FILE_PATH = "file_path"
        const val COLUMN_TITLE = "title"
        const val COLUMN_ARTIST = "artist"
        const val COLUMN_DURATION = "duration"
        const val COLUMN_ALBUM = "album"

        const val TABLE_STREET_ASSIGNMENTS = "street_assignments"
        const val COLUMN_ASSIGNMENT_ID = "id"
        const val COLUMN_STREET_NAME = "street_name"
        const val COLUMN_LATITUDE = "latitude"
        const val COLUMN_LONGITUDE = "longitude"
        const val COLUMN_SONG_ID_FK = "song_id"
        const val COLUMN_DATE_CREATED = "date_created"

        const val TABLE_MUSIC_DIRECTORIES = "music_directories"
        const val COLUMN_DIRECTORY_ID = "id"
        const val COLUMN_DIRECTORY_PATH = "path"
        const val COLUMN_DIRECTORY_NAME = "name"
        const val COLUMN_DATE_ADDED = "date_added"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createSongsTable = """
            CREATE TABLE $TABLE_SONGS (
                $COLUMN_SONG_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_FILE_PATH TEXT NOT NULL,
                $COLUMN_TITLE TEXT NOT NULL,
                $COLUMN_ARTIST TEXT NOT NULL,
                $COLUMN_DURATION INTEGER NOT NULL,
                $COLUMN_ALBUM TEXT
            )
        """.trimIndent()

        val createAssignmentsTable = """
            CREATE TABLE $TABLE_STREET_ASSIGNMENTS (
                $COLUMN_ASSIGNMENT_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_STREET_NAME TEXT NOT NULL,  -- ⚠️ SIN UNIQUE
                $COLUMN_LATITUDE REAL NOT NULL,
                $COLUMN_LONGITUDE REAL NOT NULL,
                $COLUMN_SONG_ID_FK INTEGER NOT NULL,
                $COLUMN_DATE_CREATED INTEGER NOT NULL,
                FOREIGN KEY ($COLUMN_SONG_ID_FK) REFERENCES $TABLE_SONGS($COLUMN_SONG_ID)
            )
        """.trimIndent()

        val createDirectoriesTable = """
            CREATE TABLE $TABLE_MUSIC_DIRECTORIES (
                 $COLUMN_DIRECTORY_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                 $COLUMN_DIRECTORY_PATH TEXT NOT NULL UNIQUE,
                 $COLUMN_DIRECTORY_NAME TEXT NOT NULL,
                 $COLUMN_DATE_ADDED INTEGER NOT NULL
            )
        """.trimIndent()

        db.execSQL(createSongsTable)
        db.execSQL(createAssignmentsTable)
        db.execSQL(createDirectoriesTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_STREET_ASSIGNMENTS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SONGS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_MUSIC_DIRECTORIES")
        onCreate(db)
    }
}