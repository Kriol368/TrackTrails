package com.tracktrails.domain.models

data class Song(
    val id: Long = 0,
    val filePath: String,
    val title: String,
    val artist: String,
    val duration: Long,
    val album: String? = null
)