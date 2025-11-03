package com.tracktrails.utils

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class GeocodingHelper {
    companion object {
        private const val NOMINATIM_URL = "https://nominatim.openstreetmap.org/reverse"
        private val streetCache = mutableMapOf<String, String>()
        private var lastRequestTime = 0L
        private const val MIN_REQUEST_INTERVAL = 2000L // ✅ 2 segundos entre requests

        suspend fun getStreetNameFromCoordinates(lat: Double, lon: Double): String? {
            return withContext(Dispatchers.IO) {
                try {
                    // ✅ Cache por coordenadas (aproximadas a 6 decimales)
                    val cacheKey = "${"%.6f".format(lat)}_${"%.6f".format(lon)}"
                    streetCache[cacheKey]?.let { return@withContext it }

                    // ✅ Rate limiting
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastRequestTime < MIN_REQUEST_INTERVAL) {
                        Log.d("GeocodingHelper", "Rate limiting - skipping request")
                        return@withContext null
                    }
                    lastRequestTime = currentTime

                    val urlString = "$NOMINATIM_URL?format=json&lat=$lat&lon=$lon&addressdetails=1"
                    val url = URL(urlString)
                    val connection = url.openConnection() as HttpsURLConnection
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("User-Agent", "TrackTrails-App/1.0")
                    connection.readTimeout = 10000 // ✅ 10 segundos timeout
                    connection.connectTimeout = 10000

                    connection.inputStream.bufferedReader().use { reader ->
                        val response = reader.readText()
                        Log.d("GeocodingHelper", "Nominatim response: $response")

                        val streetName = extractRoadNameFromJson(response)
                        streetName?.let { streetCache[cacheKey] = it }
                        return@withContext streetName
                    }
                } catch (e: Exception) {
                    Log.e("GeocodingHelper", "Reverse geocoding failed: ${e.message}")
                    null
                }
            }
        }

        private fun extractRoadNameFromJson(json: String): String? {
            return try {
                val jsonObject = JSONObject(json)
                val address = jsonObject.getJSONObject("address")

                // ✅ Prioridad de nombres de calles
                when {
                    address.has("road") -> address.getString("road")
                    address.has("pedestrian") -> address.getString("pedestrian")
                    address.has("footway") -> address.getString("footway")
                    address.has("path") -> address.getString("path")
                    else -> null
                }
            } catch (e: Exception) {
                Log.e("GeocodingHelper", "Failed to parse JSON", e)
                null
            }
        }

        // ✅ Limpiar cache periódicamente
        fun clearCache() {
            streetCache.clear()
        }
    }
}