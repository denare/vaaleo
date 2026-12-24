package tz.vaaleo

import androidx.core.content.edit
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.*
import org.json.JSONObject

data class Weather(val city: String, val temp: Double, val time: Long) {
    fun fresh(now: Long = System.currentTimeMillis()) = now - time in -300000L..3600000L

    val hot
        get() = if (temp >= 26) true else if (temp < 20) false else null

    val label
        get() =
            "$temp °C · Open-Meteo · " +
                java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
                    .format(java.util.Date(time))
}

private suspend fun request(
    route: String,
    body: String,
    token: String = "",
    installation: String = "",
) =
    withContext(Dispatchers.IO) {
        require(
            BuildConfig.API.startsWith("https://") ||
                (BuildConfig.DEBUG && BuildConfig.API == "http://127.0.0.1:18647")
        )
        val con = URI(BuildConfig.API + route).toURL().openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 5000
            con.readTimeout = 18000
            con.instanceFollowRedirects = false
            con.doOutput = true
            con.setRequestProperty("Content-Type", "text/plain;charset=UTF-8")
            if (route == "/session" && installation.isNotEmpty())
                con.setRequestProperty("X-Installation", installation)
            if (token.isNotEmpty()) con.setRequestProperty("Authorization", "Bearer " + token)
            con.outputStream.use { it.write(body.toByteArray()) }
            check(con.responseCode == 200)
            JSONObject(con.inputStream.bufferedReader().use { it.readText() })
        } finally {
            con.disconnect()
        }
    }

suspend fun forecast(city: String): Weather {
    val data = request("/weather", city)
    return Weather(city, data.getDouble("temp"), data.getLong("time")).also {
        require(it.fresh() && it.temp in -30.0..60.0)
    }
}

suspend fun infer(input: String, image: Boolean, prefs: android.content.SharedPreferences): Int {
    require(input.isNotBlank() && prefs.getBoolean("online", false))
    val session =
        request("/session", "start", installation = prefs.getString("installation", "").orEmpty())
    check(prefs.getBoolean("online", false))
    prefs.edit { putString("installation", session.getString("installation")) }
    val token = session.getString("token")
    return request(if (image) "/tag" else "/intent", input, token).getInt("kind")
}
