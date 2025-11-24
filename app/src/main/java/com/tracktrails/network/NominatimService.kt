package com.tracktrails.network

import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

interface NominatimService {
    suspend fun reverseGeocode(lat: Double, lon: Double): NominatimResponse?
}

class NominatimServiceImpl : NominatimService {
    private val client = KtorClient.instance
    private val baseUrl = "https://nominatim.openstreetmap.org"

    override suspend fun reverseGeocode(lat: Double, lon: Double): NominatimResponse? {
        return withContext(Dispatchers.IO) {
            try {
                val response: NominatimResponse = client.get("$baseUrl/reverse") {
                    parameter("format", "jsonv2")
                    parameter("lat", lat)
                    parameter("lon", lon)
                    parameter("addressdetails", "1")
                    parameter("zoom", "18")
                    parameter("namedetails", "0")
                }.body()

                response
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }
}

@Serializable
data class NominatimResponse(
    val place_id: Long? = null,
    val licence: String? = null,
    val osm_type: String? = null,
    val osm_id: Long? = null,
    val lat: String? = null,
    val lon: String? = null,
    val display_name: String? = null,
    val address: Address? = null
)

@Serializable
data class Address(
    val road: String? = null,
    val neighbourhood: String? = null,
    val suburb: String? = null,
    val city: String? = null,
    val county: String? = null,
    val state: String? = null,
    val postcode: String? = null,
    val country: String? = null,
    val country_code: String? = null,
    val pedestrian: String? = null,
    val footway: String? = null,
    val path: String? = null,
    val cycleway: String? = null,
    val residential: String? = null
) {
    fun getStreetName(): String? {
        return road ?: pedestrian ?: footway ?: path ?: cycleway ?: residential
    }
}