package com.tracktrails.domain.models

data class StreetAssignment(
    val id: Long = 0,
    val streetName: String,
    val latitude: Double,
    val longitude: Double,
    val songId: Long,
    val dateCreated: Long = System.currentTimeMillis()
)