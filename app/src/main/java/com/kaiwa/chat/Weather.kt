package com.kaiwa.chat

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale

/**
 * The one tool the app can run by itself.
 *
 * A chat completion is text in and text out: the model cannot look anything up, which is
 * why asking it about the weather gets an apology. What it can do is ask the app to fetch
 * something, and a `tool_calls` reply is that request. This is how the app answers one.
 *
 * Open-Meteo is what it asks, for three reasons: no account and no key, so there is no
 * second secret to keep and nothing to configure; plain HTTP GETs returning JSON, which
 * is all [ApiClient] ever needed; and free for non-commercial use, which is what this is.
 * A keyed service would have meant another field in every config file to no benefit.
 *
 * Both calls block. The caller is already on a worker thread.
 */
object Weather {

    /** The name the model calls, and the name [ApiClient] answers to. */
    const val NAME = "get_weather"

    private const val GEOCODE = "https://geocoding-api.open-meteo.com/v1/search"
    private const val FORECAST = "https://api.open-meteo.com/v1/forecast"
    private const val TIMEOUT_MS = 20_000

    /**
     * The tool as the model sees it.
     *
     * A place name rather than coordinates, because a place name is what a person types
     * and the geocoder below turns it into the numbers the forecast wants. Asking the
     * model for latitude and longitude would be asking it to guess.
     */
    fun declaration(): JSONObject = JSONObject()
        .put("type", "function")
        .put(
            "function",
            JSONObject()
                .put("name", NAME)
                .put(
                    "description",
                    "Current conditions and a three-day outlook for a place. Call this " +
                        "whenever the reply depends on the weather there."
                )
                .put(
                    "parameters",
                    JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject().put(
                                "location",
                                JSONObject()
                                    .put("type", "string")
                                    .put(
                                        "description",
                                        "City or place name, for example \"München\" " +
                                            "or \"Kyoto, Japan\"."
                                    )
                            )
                        )
                        .put("required", JSONArray().put("location"))
                )
        )

    /**
     * Looks [location] up and answers with a short block of facts.
     *
     * Everything that can go wrong comes back as text rather than as an exception. The
     * model then gets to say what happened, which reads better in the transcript than the
     * whole send failing because a weather service was briefly busy - and a wrong or
     * missing place name is an ordinary thing for a person to type.
     */
    fun run(location: String): String {
        val place = try {
            geocode(location)
        } catch (e: Exception) {
            return "The weather lookup could not run: ${reason(e)}."
        } ?: return "No place called \"$location\" was found."

        return try {
            forecast(place)
        } catch (e: Exception) {
            "The weather lookup could not run: ${reason(e)}."
        }
    }

    private data class Place(
        val label: String,
        val latitude: Double,
        val longitude: Double,
        val timezone: String
    )

    /** Name to coordinates, which is the step that decides whether the rest is any use. */
    private fun geocode(location: String): Place? {
        val url = "$GEOCODE?name=${encode(location)}&count=1&language=en&format=json"
        val results = JSONObject(get(url)).optJSONArray("results") ?: return null
        if (results.length() == 0) return null

        val first = results.getJSONObject(0)
        val label = listOf("name", "admin1", "country")
            .map { first.optString(it).trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(", ")

        return Place(
            label = label,
            latitude = first.getDouble("latitude"),
            longitude = first.getDouble("longitude"),
            timezone = first.optString("timezone")
        )
    }

    private fun forecast(place: Place): String {
        val url = "$FORECAST?latitude=${place.latitude}&longitude=${place.longitude}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&forecast_days=3&timezone=${encode(place.timezone)}"

        val json = JSONObject(get(url))
        val current = json.getJSONObject("current")
        val daily = json.getJSONObject("daily")
        val days = daily.getJSONArray("time")

        val out = StringBuilder()
        out.append("Weather for ").append(place.label).append('\n')
        out.append("Now: ").append(oneDecimal(current.getDouble("temperature_2m")))
            .append("°C (feels like ").append(oneDecimal(current.getDouble("apparent_temperature")))
            .append("°C), humidity ").append(current.getInt("relative_humidity_2m"))
            .append("%, wind ").append(oneDecimal(current.getDouble("wind_speed_10m")))
            .append(" km/h, ").append(describe(current.getInt("weather_code")))

        for (i in 0 until days.length()) {
            out.append('\n')
            out.append(if (i == 0) "Today" else days.getString(i)).append(": ")
                .append(oneDecimal(daily.getJSONArray("temperature_2m_min").getDouble(i)))
                .append(" to ")
                .append(oneDecimal(daily.getJSONArray("temperature_2m_max").getDouble(i)))
                .append("°C, ").append(describe(daily.getJSONArray("weather_code").getInt(i)))

            val chance = daily.optJSONArray("precipitation_probability_max")
            if (chance != null && !chance.isNull(i)) {
                out.append(", ").append(chance.getInt(i)).append("% chance of precipitation")
            }
        }

        return out.toString()
    }

    /**
     * One decimal place, forced to a full stop rather than the device's locale. A comma
     * would be right for a German reader and wrong for the JSON-minded model reading it,
     * and the model is the only reader this string ever has.
     */
    private fun oneDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)

    /** WMO codes, which is what Open-Meteo reports the sky as. */
    private fun describe(code: Int): String = when (code) {
        0 -> "clear sky"
        1 -> "mainly clear"
        2 -> "partly cloudy"
        3 -> "overcast"
        45, 48 -> "fog"
        51, 53, 55 -> "drizzle"
        56, 57 -> "freezing drizzle"
        61, 63, 65 -> "rain"
        66, 67 -> "freezing rain"
        71, 73, 75 -> "snow"
        77 -> "snow grains"
        80, 81, 82 -> "rain showers"
        85, 86 -> "snow showers"
        95 -> "thunderstorm"
        96, 99 -> "thunderstorm with hail"
        else -> "weather code $code"
    }

    private fun get(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Kaiwa/${BuildConfig.VERSION_NAME} (Android)")
        }
        return try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode}")
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun reason(e: Exception): String = when (e) {
        is UnknownHostException -> "it could not reach the weather service"
        is SocketTimeoutException -> "the weather service did not answer in time"
        else -> e.message ?: e.javaClass.simpleName
    }
}
