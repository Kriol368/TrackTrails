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

        suspend fun getStreetNameFromCoordinates(lat: Double, lon: Double): String? {
            return withContext(Dispatchers.IO) {
                try {
                    val urlString = "$NOMINATIM_URL?format=json&lat=$lat&lon=$lon&addressdetails=1"
                    val url = URL(urlString)
                    val connection = url.openConnection() as HttpsURLConnection
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("User-Agent", "TrackTrails-App/1.0")

                    connection.inputStream.bufferedReader().use { reader ->
                        val response = reader.readText()
                        Log.d("GeocodingHelper", "Nominatim response: $response")

                        return@withContext extractRoadNameFromJson(response)
                    }
                } catch (e: Exception) {
                    Log.e("GeocodingHelper", "Reverse geocoding failed", e)
                    null
                }
            }
        }

        private fun extractRoadNameFromJson(json: String): String? {
            return try {
                val jsonObject = JSONObject(json)
                val address = jsonObject.getJSONObject("address")
                if (address.has("road")) {
                    address.getString("road")
                } else if (address.has("pedestrian")) {
                    address.getString("pedestrian")
                } else if (address.has("footway")) {
                    address.getString("footway")
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.e("GeocodingHelper", "Failed to parse JSON", e)
                null
            }
        }
    }
}