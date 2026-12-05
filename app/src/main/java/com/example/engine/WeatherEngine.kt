package com.example.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.local.CachedWeatherRecord
import com.example.data.local.WeatherCacheStore
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OpenMeteoForecastResponse(
    val current: OpenMeteoCurrentWeather? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoCurrentWeather(
    @Json(name = "temperature_2m") val temperature2m: Double? = null,
    @Json(name = "weather_code") val weatherCode: Int? = null,
    @Json(name = "is_day") val isDay: Int? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoGeocodingResponse(
    val results: List<OpenMeteoGeoResult>? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoGeoResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val admin1: String? = null
)

interface OpenMeteoForecastApi {
    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weather_code,is_day",
        @Query("timezone") timezone: String = "auto"
    ): OpenMeteoForecastResponse
}

interface OpenMeteoGeocodingApi {
    @GET("v1/search")
    suspend fun searchCity(
        @Query("name") name: String,
        @Query("count") count: Int = 5,
        @Query("language") language: String = "id"
    ): OpenMeteoGeocodingResponse
}

data class ManualCityPreset(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

object WeatherClassifier {
    /**
     * Maps official WMO Weather interpretation codes from Open-Meteo to MONYET AI WeatherCondition.
     */
    fun classifyWmoCode(wmoCode: Int?): WeatherCondition {
        if (wmoCode == null || wmoCode < 0) return WeatherCondition.UNKNOWN
        return when (wmoCode) {
            0, 1 -> WeatherCondition.CLEAR
            2 -> WeatherCondition.PARTLY_CLOUDY
            3, 45, 48 -> WeatherCondition.OVERCAST
            in 51..67, in 71..77, in 80..86, in 95..99 -> WeatherCondition.RAINY
            else -> WeatherCondition.PARTLY_CLOUDY
        }
    }
}

class WeatherRepository(
    private val context: Context,
    private val cacheStore: WeatherCacheStore
) {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val forecastApi: OpenMeteoForecastApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoForecastApi::class.java)
    }

    private val geocodingApi: OpenMeteoGeocodingApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://geocoding-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoGeocodingApi::class.java)
    }

    val presetCities: List<ManualCityPreset> = listOf(
        ManualCityPreset("Jakarta", -6.2088, 106.8456),
        ManualCityPreset("Bandung", -6.9175, 107.6191),
        ManualCityPreset("Surabaya", -7.2575, 112.7521),
        ManualCityPreset("Yogyakarta", -7.7956, 110.3695),
        ManualCityPreset("Denpasar, Bali", -8.6705, 115.2126),
        ManualCityPreset("Medan", 3.5952, 98.6722)
    )

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun loadCachedWeather(): WeatherState {
        val cached = cacheStore.getCachedWeatherOnce()
        val offline = !isNetworkAvailable()
        return cached.toWeatherState(isFromCache = true, isOffline = offline)
    }

    suspend fun refreshWeatherForManualLocation(preset: ManualCityPreset): WeatherState {
        return fetchAndCacheWeather(
            lat = preset.latitude,
            lon = preset.longitude,
            locationName = preset.name,
            isManual = true
        )
    }

    suspend fun refreshWeatherUsingDeviceLocationIfPermitted(): WeatherState {
        if (!hasLocationPermission()) {
            val cached = cacheStore.getCachedWeatherOnce()
            return cached.toWeatherState(
                isFromCache = true,
                isOffline = !isNetworkAvailable(),
                overrideNote = "Izin lokasi belum diberikan; memakai lokasi manual/cache."
            )
        }
        val location = getLastKnownDeviceLocation()
        if (location == null) {
            val cached = cacheStore.getCachedWeatherOnce()
            return fetchAndCacheWeather(
                lat = cached.latitude,
                lon = cached.longitude,
                locationName = if (cached.locationName == "Lokasi Belum Dipilih") "Lokasi Perangkat" else cached.locationName,
                isManual = false
            )
        }
        return fetchAndCacheWeather(
            lat = location.latitude,
            lon = location.longitude,
            locationName = "Lokasi Perangkat (${String.format("%.2f", location.latitude)}, ${String.format("%.2f", location.longitude)})",
            isManual = false
        )
    }

    suspend fun refreshCurrentWeather(): WeatherState {
        val cached = cacheStore.getCachedWeatherOnce()
        if (!cached.isManualLocation && hasLocationPermission()) {
            return refreshWeatherUsingDeviceLocationIfPermitted()
        }
        return fetchAndCacheWeather(
            lat = cached.latitude,
            lon = cached.longitude,
            locationName = if (cached.locationName == "Lokasi Belum Dipilih") "Jakarta (Default)" else cached.locationName,
            isManual = cached.isManualLocation
        )
    }

    suspend fun searchManualCities(query: String): List<ManualCityPreset> = withContext(Dispatchers.IO) {
        if (query.isBlank() || !isNetworkAvailable()) {
            return@withContext presetCities.filter { it.name.contains(query, ignoreCase = true) }
        }
        try {
            val response = geocodingApi.searchCity(query.trim())
            response.results.orEmpty().map {
                val suffix = listOfNotNull(it.admin1, it.country).joinToString(", ")
                val label = if (suffix.isNotBlank()) "${it.name}, $suffix" else it.name
                ManualCityPreset(label, it.latitude, it.longitude)
            }
        } catch (e: Exception) {
            Log.w(TAG, "City search failed offline/network", e)
            presetCities.filter { it.name.contains(query, ignoreCase = true) }
        }
    }

    private suspend fun fetchAndCacheWeather(
        lat: Double,
        lon: Double,
        locationName: String,
        isManual: Boolean
    ): WeatherState = withContext(Dispatchers.IO) {
        val cached = cacheStore.getCachedWeatherOnce()
        if (!isNetworkAvailable()) {
            return@withContext cached.toWeatherState(
                isFromCache = true,
                isOffline = true,
                overrideNote = "Offline: memakai cache cuaca terakhir (${cached.locationName})."
            )
        }
        try {
            val response = forecastApi.getCurrentWeather(latitude = lat, longitude = lon)
            val current = response.current
            val code = current?.weatherCode
            val condition = WeatherClassifier.classifyWmoCode(code)
            val record = CachedWeatherRecord(
                conditionName = condition.id,
                temperatureCelsius = current?.temperature2m,
                locationName = locationName,
                latitude = lat,
                longitude = lon,
                isManualLocation = isManual,
                fetchedAtEpochMs = System.currentTimeMillis(),
                wmoCode = code ?: -1
            )
            cacheStore.saveWeather(record)
            record.toWeatherState(
                isFromCache = false,
                isOffline = false,
                overrideNote = "Open-Meteo live (${condition.indonesianLabel})"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Open-Meteo weather fetch failed, falling back to cache", e)
            cached.toWeatherState(
                isFromCache = true,
                isOffline = true,
                overrideNote = "Gagal memuat cuaca; memakai cache lokal."
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownDeviceLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        return providers.mapNotNull { provider ->
            try {
                lm.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            } catch (_: Exception) {
                null
            }
        }.maxByOrNull { it.time }
    }

    private fun CachedWeatherRecord.toWeatherState(
        isFromCache: Boolean,
        isOffline: Boolean,
        overrideNote: String? = null
    ): WeatherState {
        val cond = WeatherCondition.fromId(conditionName)
        return WeatherState(
            condition = cond,
            temperatureCelsius = temperatureCelsius,
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            isManualLocation = isManualLocation,
            isFromCache = isFromCache,
            isOffline = isOffline,
            fetchedAtEpochMs = fetchedAtEpochMs,
            statusNote = overrideNote ?: if (fetchedAtEpochMs == 0L) "Belum ada data cuaca" else "Cache cuaca tersimpan"
        )
    }

    private companion object {
        const val TAG = "WeatherRepository"
    }
}
