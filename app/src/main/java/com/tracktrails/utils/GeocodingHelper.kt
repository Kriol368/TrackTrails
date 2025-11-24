package com.tracktrails.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

object GeocodingHelper {
    private val streetCache = mutableMapOf<String, String>()
    private var lastRequestTime = 0L
    private const val MIN_REQUEST_INTERVAL = 1000L

    suspend fun getStreetNameFromCoordinates(lat: Double, lon: Double): String? {
        return withContext(Dispatchers.IO) {
            try {
                val cacheKey = "${"%.6f".format(lat)}_${"%.6f".format(lon)}"

                streetCache[cacheKey]?.let {
                    return@withContext it
                }

                val currentTime = System.currentTimeMillis()
                if (currentTime - lastRequestTime < MIN_REQUEST_INTERVAL) {
                    return@withContext null
                }
                lastRequestTime = currentTime

                val urlString = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lon&addressdetails=1"
                val url = URL(urlString)
                val connection = url.openConnection() as HttpsURLConnection

                connection.requestMethod = "GET"
                connection.setRequestProperty("User-Agent", "TrackTrails-App/1.0")
                connection.readTimeout = 10000
                connection.connectTimeout = 10000

                val responseCode = connection.responseCode
                if (responseCode == 200) {
                    connection.inputStream.bufferedReader().use { reader ->
                        val response = reader.readText()
                        val streetName = extractRoadNameFromJson(response)
                        streetName?.let {
                            streetCache[cacheKey] = it
                        }
                        return@withContext streetName
                    }
                } else {
                    return@withContext null
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    private fun extractRoadNameFromJson(json: String): String? {
        return try {
            val jsonObject = JSONObject(json)
            val address = jsonObject.getJSONObject("address")

            when {
                address.has("road") -> address.getString("road")
                address.has("pedestrian") -> address.getString("pedestrian")
                address.has("footway") -> address.getString("footway")
                address.has("path") -> address.getString("path")
                address.has("cycleway") -> address.getString("cycleway")
                address.has("residential") -> address.getString("residential")
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun clearCache() {
        streetCache.clear()
    }

    fun getCacheSize(): Int = streetCache.size
}