// OpenMeteo.kt
//
// Reference implementation of the data layer for the Android app + Glance widget.
// Drop into the shared data package.
//
// Mirrors the JS in ../../../rain.jsx — buildUrl, fetchRain, searchPlaces.

package com.example.rainhistory.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// ---- Models ----

@Serializable
data class Location(
    val id: String,
    val name: String,
    val lat: Double,
    val lon: Double,
    val tz: String
)

@Serializable
data class Config(
    val locations: List<Location>,
    val windowDays: Int
) {
    companion object {
        val DEFAULT = Config(
            locations = listOf(
                Location("sainte-lucie", "Sainte-Lucie", 46.13, -74.30, "America/Montreal")
            ),
            windowDays = 14
        )
    }
}

data class LocationData(val rain: Double, val et: Double) {
    val net: Double get() = rain - et
}

class HttpError(val code: Int) : Exception("HTTP $code")

// ---- URL construction ----

object OpenMeteo {
    private const val DAILY_FIELDS = "precipitation_sum,et0_fao_evapotranspiration"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun dataUrl(loc: Location, days: Int): String {
        val past = maxOf(0, days - 1)
        return "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${loc.lat}&longitude=${loc.lon}" +
            "&daily=$DAILY_FIELDS" +
            "&past_days=$past&forecast_days=1" +
            "&timezone=${enc(loc.tz)}"
    }

    fun geocodeUrl(query: String): String =
        "https://geocoding-api.open-meteo.com/v1/search" +
            "?name=${enc(query)}&count=5&language=en&format=json"

    // ---- Fetch ----

    @Serializable
    private data class DailyBlock(
        val precipitation_sum: List<Double?>? = null,
        val et0_fao_evapotranspiration: List<Double?>? = null
    )

    @Serializable
    private data class DailyResponse(val daily: DailyBlock? = null)

    suspend fun fetch(loc: Location, days: Int): LocationData = withContext(Dispatchers.IO) {
        val text = httpGet(dataUrl(loc, days))
        val parsed = json.decodeFromString<DailyResponse>(text)
        val rain = parsed.daily?.precipitation_sum.orEmpty().sumOf { it ?: 0.0 }
        val et   = parsed.daily?.et0_fao_evapotranspiration.orEmpty().sumOf { it ?: 0.0 }
        LocationData(rain, et)
    }

    suspend fun fetchAll(config: Config): Map<String, LocationData> = coroutineScope {
        config.locations.map { loc ->
            async { loc.id to runCatching { fetch(loc, config.windowDays) }.getOrNull() }
        }.awaitAll().mapNotNull { (id, data) ->
            data?.let { id to it }
        }.toMap()
    }

    // ---- Geocoding ----

    @Serializable
    private data class GeoHit(
        val id: Int,
        val name: String,
        val admin1: String? = null,
        val country_code: String? = null,
        val latitude: Double,
        val longitude: Double,
        val timezone: String? = null
    )

    @Serializable
    private data class GeoResponse(val results: List<GeoHit>? = null)

    data class GeoResult(
        val id: String,
        val name: String,
        val sub: String,
        val location: Location
    )

    suspend fun search(query: String): List<GeoResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        runCatching {
            val text = httpGet(geocodeUrl(query))
            val parsed = json.decodeFromString<GeoResponse>(text)
            parsed.results.orEmpty().map { hit ->
                val display = listOfNotNull(hit.name, hit.admin1).joinToString(", ")
                GeoResult(
                    id = "geo-${hit.id}",
                    name = display,
                    sub = hit.country_code ?: "",
                    location = Location(
                        id = "geo-${hit.id}",
                        name = display,
                        lat = hit.latitude,
                        lon = hit.longitude,
                        tz = hit.timezone ?: "auto"
                    )
                )
            }
        }.getOrDefault(emptyList())
    }

    // ---- Low-level HTTP ----

    private fun httpGet(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw HttpError(code)
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

// ---- Window options ----

object WindowDays {
    val options: List<Pair<String, Int>> = listOf(
        "1d" to 1, "7d" to 7, "14d" to 14, "30d" to 30, "90d" to 90
    )
    const val DEFAULT = 14
}
