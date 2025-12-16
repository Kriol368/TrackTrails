package com.tracktrails.domain.models

data class StreetAssignment(
    val id: Long = 0,
    val streetName: String,
    val latitude: Double,
    val longitude: Double,
    val songFilePath: String,
    val dateCreated: Long = System.currentTimeMillis()
)