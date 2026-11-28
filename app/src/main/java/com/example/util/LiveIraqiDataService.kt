package com.example.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

enum class IraqiGovernorate(
    val nameAr: String,
    val lat: Double,
    val lon: Double
) {
    BAGHDAD("بغداد", 33.3152, 44.3661),
    BASRA("البصرة", 30.5085, 47.7804),
    ERBIL("أربيل", 36.1911, 44.0092),
    MOSUL("الموصل", 36.3489, 43.1577),
    NAJAF("النجف الأشرف", 31.9985, 44.3398),
    KARBALA("كربلاء المقدسة", 32.6160, 44.0249),
    KIRKUK("كركوك", 35.4681, 44.3922),
    SULAYMANIYAH("السليمانية", 35.5613, 45.4304)
}

data class LiveWeatherSnapshot(
    val governorate: IraqiGovernorate,
    val tempCelsius: Double,
    val feelsLikeCelsius: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val conditionAr: String,
    val sunriseTime: String,
    val sunsetTime: String,
    val observedTime: String
)

data class LiveCurrencyRateSnapshot(
    val iqdPer1Usd: Double,
    val iqdPer100Usd: Long,
    val eurPer100Usd: Double,
    val tryPer100Usd: Double,
    val lastUpdatedUtc: String
)

sealed interface LiveDataResult<out T> {
    data object Loading : LiveDataResult<Nothing>
    data class Success<T>(val data: T) : LiveDataResult<T>
    data class Error(val message: String) : LiveDataResult<Nothing>
}

object LiveIraqiDataService {
    private const val PREFS_NAME = "siraj_prefs"
    private const val KEY_SELECTED_GOV = "selected_iraqi_gov"

    fun loadSavedGovernorate(context: Context): IraqiGovernorate {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SELECTED_GOV, null)
        return IraqiGovernorate.entries.firstOrNull { it.name == raw } ?: IraqiGovernorate.BAGHDAD
    }

    fun saveGovernorate(context: Context, gov: IraqiGovernorate) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_GOV, gov.name)
            .apply()
    }

    suspend fun fetchLiveWeather(gov: IraqiGovernorate): LiveDataResult<LiveWeatherSnapshot> =
        withContext(Dispatchers.IO) {
            try {
                val urlStr = String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                        "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                        "&daily=sunrise,sunset&timezone=Asia%%2FBaghdad&forecast_days=1",
                    gov.lat,
                    gov.lon
                )
                val body = httpGetString(urlStr)
                val json = JSONObject(body)
                val current = json.getJSONObject("current")
                val daily = json.getJSONObject("daily")

                val temp = current.getDouble("temperature_2m")
                val feelsLike = current.getDouble("apparent_temperature")
                val humidity = current.getInt("relative_humidity_2m")
                val wind = current.getDouble("wind_speed_10m")
                val code = current.getInt("weather_code")
                val rawTime = current.optString("time", "")
                val observedTime = rawTime.substringAfter("T", rawTime)

                val sunriseRaw = daily.getJSONArray("sunrise").optString(0, "")
                val sunsetRaw = daily.getJSONArray("sunset").optString(0, "")

                LiveDataResult.Success(
                    LiveWeatherSnapshot(
                        governorate = gov,
                        tempCelsius = temp,
                        feelsLikeCelsius = feelsLike,
                        humidityPercent = humidity,
                        windSpeedKmh = wind,
                        conditionAr = mapWmoWeatherCodeAr(code),
                        sunriseTime = sunriseRaw.substringAfter("T", sunriseRaw),
                        sunsetTime = sunsetRaw.substringAfter("T", sunsetRaw),
                        observedTime = observedTime
                    )
                )
            } catch (_: Exception) {
                LiveDataResult.Error("تعذر جلب حالة الطقس الحية حالياً. تأكد من اتصال الإنترنت.")
            }
        }

    suspend fun fetchLiveUsdRates(): LiveDataResult<LiveCurrencyRateSnapshot> =
        withContext(Dispatchers.IO) {
            try {
                val body = httpGetString("https://open.er-api.com/v6/latest/USD")
                val json = JSONObject(body)
                if (json.optString("result") != "success") {
                    return@withContext LiveDataResult.Error("تعذر تحديث أسعار الصرف المباشرة.")
                }
                val rates = json.getJSONObject("rates")
                val iqd = rates.getDouble("IQD")
                val eur = rates.optDouble("EUR", 0.0)
                val tryRate = rates.optDouble("TRY", 0.0)
                val updated = json.optString("time_last_update_utc", "").take(22)

                LiveDataResult.Success(
                    LiveCurrencyRateSnapshot(
                        iqdPer1Usd = iqd,
                        iqdPer100Usd = (iqd * 100.0).toLong(),
                        eurPer100Usd = eur * 100.0,
                        tryPer100Usd = tryRate * 100.0,
                        lastUpdatedUtc = updated
                    )
                )
            } catch (_: Exception) {
                LiveDataResult.Error("تعذر جلب سعر الصرف العالمي حالياً. تأكد من الإنترنت.")
            }
        }

    private fun httpGetString(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9000
            readTimeout = 9000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun mapWmoWeatherCodeAr(code: Int): String = when (code) {
        0 -> "صافي ومشمس"
        1 -> "صافي غالباً"
        2 -> "غائم جزئياً"
        3 -> "غائم كلياً"
        45, 48 -> "ضباب أو عوالق"
        51, 53, 55 -> "رذاذ خفيف"
        61, 63, 65 -> "أمطار"
        71, 73, 75, 77 -> "ثلوج"
        80, 81, 82 -> "زخات مطر"
        95, 96, 99 -> "عواصف رعدية"
        else -> "متقلب"
    }
}
