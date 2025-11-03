package com.tracktrails.domain.models

data class MusicDirectory(
    val id: Long = 0,
    val path: String,
    val name: String,
    val dateAdded: Long = System.currentTimeMillis()
)