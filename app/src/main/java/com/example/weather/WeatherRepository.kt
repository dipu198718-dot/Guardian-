package com.example.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import com.example.data.local.WeatherCacheDao
import com.example.data.local.WeatherCacheEntity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    val current: CurrentWeatherDto? = null,
    val daily: DailyWeatherDto? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
    val temperature_2m: Double = 0.0,
    val weather_code: Int = 0,
    val wind_speed_10m: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class DailyWeatherDto(
    val precipitation_probability_max: List<Int>? = null,
    val temperature_2m_max: List<Double>? = null,
    val temperature_2m_min: List<Double>? = null
)

interface OpenMeteoService {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weather_code,wind_speed_10m",
        @Query("daily") daily: String = "precipitation_probability_max,temperature_2m_max,temperature_2m_min",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 2
    ): OpenMeteoResponse
}

sealed interface WeatherResult {
    data class Live(val weather: WeatherCacheEntity) : WeatherResult
    data class OfflineCached(val weather: WeatherCacheEntity, val formattedTime: String) : WeatherResult
    data class Unavailable(val reason: String) : WeatherResult
}

class WeatherRepository(
    private val context: Context,
    private val weatherCacheDao: WeatherCacheDao
) {
    val cachedWeather: Flow<WeatherCacheEntity?> = weatherCacheDao.observeLatest()

    private val api: OpenMeteoService by lazy {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoService::class.java)
    }

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    fun isNetworkOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun fetchWeather(): WeatherResult = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) {
            val cached = weatherCacheDao.getLatestOnce()
            return@withContext if (cached != null) {
                WeatherResult.OfflineCached(cached, formatTimestamp(cached.cachedAtMillis))
            } else {
                WeatherResult.Unavailable("Location permission chahiye taaki main tumhare area ka mausam bata sakun.")
            }
        }

        if (!isNetworkOnline()) {
            val cached = weatherCacheDao.getLatestOnce()
            return@withContext if (cached != null) {
                WeatherResult.OfflineCached(cached, formatTimestamp(cached.cachedAtMillis))
            } else {
                WeatherResult.Unavailable("Internet band hai aur abhi koi cached weather save nahi hai.")
            }
        }

        val location = getBestLastKnownLocation()
        if (location == null) {
            val cached = weatherCacheDao.getLatestOnce()
            return@withContext if (cached != null) {
                WeatherResult.OfflineCached(cached, formatTimestamp(cached.cachedAtMillis))
            } else {
                WeatherResult.Unavailable("Device location abhi available nahi hai. GPS/Location ON karke dobara try karein.")
            }
        }

        return@withContext try {
            val response = api.getForecast(location.latitude, location.longitude)
            val current = response.current ?: throw IllegalStateException("Missing current weather")
            val todayRain = response.daily?.precipitation_probability_max?.firstOrNull() ?: 0
            val tomorrowRain = response.daily?.precipitation_probability_max?.getOrNull(1) ?: 0
            val tomorrowMax = response.daily?.temperature_2m_max?.getOrNull(1) ?: current.temperature_2m
            val cityLabel = resolveCityLabel(location.latitude, location.longitude)

            val entity = WeatherCacheEntity(
                id = 1,
                latitude = location.latitude,
                longitude = location.longitude,
                locationLabel = cityLabel,
                temperatureC = current.temperature_2m,
                conditionText = weatherCodeToDescription(current.weather_code),
                rainProbabilityPercent = todayRain,
                windKph = current.wind_speed_10m,
                tomorrowRainChancePercent = tomorrowRain,
                tomorrowSummary = "Kal max ${"%.0f".format(tomorrowMax)}°C aur barish ke $tomorrowRain% chances hain.",
                cachedAtMillis = System.currentTimeMillis()
            )
            weatherCacheDao.upsert(entity)
            WeatherResult.Live(entity)
        } catch (e: Exception) {
            val cached = weatherCacheDao.getLatestOnce()
            if (cached != null) {
                WeatherResult.OfflineCached(cached, formatTimestamp(cached.cachedAtMillis))
            } else {
                WeatherResult.Unavailable("Weather API se connect nahi ho paya: ${e.localizedMessage}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        return providers.mapNotNull { p ->
            runCatching { lm.getLastKnownLocation(p) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    @Suppress("DEPRECATION")
    private fun resolveCityLabel(lat: Double, lon: Double): String {
        return runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val list = geocoder.getFromLocation(lat, lon, 1)
            val addr = list?.firstOrNull()
            addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: "Your Area"
        }.getOrDefault("Your Area")
    }

    private fun weatherCodeToDescription(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65 -> "Rainy"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Moderate Weather"
    }

    suspend fun buildTimedSpokenBriefing(
        slotLabel: String,
        allowUnavailableMessage: Boolean = false
    ): String? {
        return when (val res = fetchWeather()) {
            is WeatherResult.Live -> formatFriendlySpokenReport(slotLabel, res.weather, null)
            is WeatherResult.OfflineCached -> formatFriendlySpokenReport(slotLabel, res.weather, res.formattedTime)
            is WeatherResult.Unavailable -> if (allowUnavailableMessage) res.reason else null
        }
    }

    fun formatFriendlySpokenReport(
        slotLabel: String,
        weather: WeatherCacheEntity,
        cachedTime: String?
    ): String {
        val careTip = when {
            weather.rainProbabilityPercent >= 40 -> "Baarish ka chance ${weather.rainProbabilityPercent}% hai, bahar niklo toh chhata zaroor rakh lena!"
            weather.temperatureC >= 34.0 -> "Aaj garmi zyada hai, paani saath rakhna aur dhoop se bachna!"
            weather.temperatureC <= 15.0 -> "Thand kaafi hai, garam kapde pehen ke rehna apna khayal rakhna!"
            else -> "Mausam badhiya hai, apna khayal rakhna!"
        }
        val tempRounded = "%.0f".format(weather.temperatureC)
        return if (cachedTime == null) {
            "Good $slotLabel! Time par weather report: abhi ${weather.locationLabel} mein temperature $tempRounded degree Celsius hai, mausam ${weather.conditionText} hai aur baarish ke ${weather.rainProbabilityPercent}% chances hain. ${weather.tomorrowSummary} $careTip"
        } else {
            "Good $slotLabel! Abhi net offline hai, par $cachedTime ki saved weather report ke mutabik ${weather.locationLabel} mein temperature $tempRounded degree (${weather.conditionText}) aur baarish ke ${weather.rainProbabilityPercent}% chances the. $careTip"
        }
    }

    fun formatTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return sdf.format(Date(millis))
    }
}
